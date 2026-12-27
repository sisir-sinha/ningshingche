#!/usr/bin/env python3
"""Build the dashboard's database map from the SQL that created the database.

    python3 schema/build_database_map.py            # write the map
    python3 schema/build_database_map.py --check    # fail if it is stale

Why a generated file instead of a live query: the dashboard is a static GitHub
Pages site holding a publishable key, and PostgREST only serves tables — it has
no information_schema endpoint. So the field-by-field architecture view is
compiled from the DDL that the project keeps under version control and shipped
as an asset. `schema.js` then compares that map with the columns each table
actually answers with, which turns "a field exists only in the live database"
from a surprise into a row on screen.

Inputs:  backend/supabase/schema.sql, backend/supabase/migrations/*.sql
Output:  backend/assets/js/schema-catalog.js

The interesting part is RLS. Most policies in this project are created from
inside `do $$ ... $$` blocks with `execute format('create policy ...')`, so a
plain statement parser sees none of them. `expand_dynamic_policies` reads the
loop headers those blocks iterate over, substitutes `%I`/`%L` the way Postgres
would, and then parses the resulting statement — which is how the map can say
"content_reports is readable by a role that holds the `forum` menu permission".
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCHEMA_FILE = os.path.join("backend", "supabase", "schema.sql")
MIGRATION_DIR = os.path.join("backend", "supabase", "migrations")
DASHBOARD_DIR = os.path.join("backend", "assets", "js")
APP_DIR = os.path.join("app", "src", "main")
OUTPUT = os.path.join("backend", "assets", "js", "schema-catalog.js")

SCHEMA_PREFIX = r"(?:public|auth|storage)"
CONSTRAINT_STARTS = ("primary", "foreign", "unique", "check", "exclude", "constraint", "like")
SQL_WORDS = {"on", "where", "using", "group", "order", "left", "right", "inner", "full",
             "outer", "cross", "lateral", "join", "as", "and", "or", "union", "limit",
             "select", "from", "with", "is", "not", "in", "exists", "case", "when"}

TYPES = [
    "double precision", "character varying", "timestamp with time zone",
    "timestamp without time zone", "time with time zone", "time without time zone",
    "timestamptz", "timetz", "varchar", "character", "smallint", "integer",
    "bigint", "boolean", "numeric", "decimal", "serial", "bigserial", "uuid",
    "jsonb", "json", "text", "date", "time", "bytea", "interval", "money", "xml",
    "inet", "cidr", "macaddr", "tsvector", "tsquery", "bit", "real",
    "int2", "int4", "int8", "oid", "regclass", "regprocedure", "array",
]
TYPE_RE = re.compile(
    r"^(?P<type>" + "|".join(re.escape(t) for t in TYPES) + r")"
    r"(?P<set>[]]|\s*\(\s*[\d.]+\s*(?:,\s*[\d.]+\s*)?\))?"
    r"(?P<arr>(\s*\[\s*\])*|\s+array\b)?"
    r"(?P<tz>\s+(?:with|without)\s+time\s+zone)?",
    re.IGNORECASE,
)
MODIFIERS = ("not null", "null", "default", "primary key", "unique", "references",
             "generated", "check", "constraint", "collate", "storage", "compression")

DOMAINS = [
    ("identity", "People & accounts", "fa-user-circle",
     "Readers, their profiles, terms consent, blocks, and account deletion."),
    ("moderation", "Moderation & safety", "fa-shield-check",
     "Reports, evidence, appeals, account events, and the audit trail behind each decision."),
    ("content", "Articles & editorial", "fa-newspaper",
     "Published articles, reader submissions, categories, tags, authors, and books."),
    ("discussion", "Comments & forum", "fa-comment-dots",
     "Article comments, forum threads, answers, reactions, and their edit guards."),
    ("media", "Media & music", "fa-photo-film-music",
     "Galleries, videos, audio tracks, playlists, and plays."),
    ("engagement", "Reading & notifications", "fa-chart-line",
     "Page views, reading activity, notifications, and staff messages."),
    ("i18n", "Language & translation", "fa-language",
     "Interface translation files served to the app."),
    ("access", "Dashboard access control", "fa-user-shield",
     "Dashboard logins, sessions, roles, and the menu permissions each role holds."),
    ("storage", "Files & buckets", "fa-folder-open",
     "Supabase Storage objects behind PDF and music uploads."),
    ("system", "Configuration", "fa-sliders",
     "Site settings and everything the dashboard stores that is not content."),
]
DOMAIN_ORDER = [d[0] for d in DOMAINS]

DOMAIN_RULES = [
    (("dashboard_",), "access"),
    (("moderation_", "content_report", "user_block", "account_deletion", "ugc_consent", "consent"), "moderation"),
    (("forum",), "discussion"),
    (("comment",), "discussion"),
    (("language",), "i18n"),
    (("music", "playlist", "gallery", "video", "media"), "media"),
    (("author", "categor", "blog", "submitted_", "pdf_book", "book", "contributor"), "content"),
    (("content_view", "reader_activity", "notification", "admin_message", "reading_list"), "engagement"),
    (("profile", "user", "account", "terms", "reader"), "identity"),
    (("setting", "site", "config"), "system"),
]

# Files that touch everything: they are references, not the screen that owns a table.
CROSS_CUTTING = {"api.js", "app.js", "config.js", "utils.js", "components.js", "crud.js",
                 "dashboard.js", "backup.js", "importer.js", "editor.js", "media.js", "schema.js"}

# Words a `status` comparison also picks up from non-domain code (promise states,
# filter defaults), which must not be presented as a table's vocabulary.
STATUS_NOISE = {"all", "fulfilled", "error", "ok", "true", "false",
                "string", "object", "number", "array", "null", "undefined"}

PROTECTED_COLUMNS = {"id", "lang", "key", "created_at", "updated_at", "last_seen_at",
                     "locked_until", "password_hash", "session_hash", "token_hash", "secret"}

MANAGED_TABLES = {
    "users": ("identity", "auth.users", "Supabase-managed reader accounts. The project never creates it; every `user_id`/`reporter_user_id` in the app points here.", [
        ("id", "uuid", "primary", "auth.uid() compares against this"),
        ("email", "text", "", "sign-in identity"),
        ("app_metadata", "jsonb", "", "role claims read by the dashboard helpers"),
        ("last_sign_in_at", "timestamptz", "", "surfaced on the Registered-users page"),
    ]),
    "objects": ("storage", "storage.objects", "Supabase-managed Storage objects. The buckets and their policies are the project's; the columns are not.", [
        ("id", "uuid", "primary", None),
        ("bucket_id", "text", "", "the only column any policy here filters on"),
        ("name", "text", "", "path inside the bucket"),
        ("metadata", "jsonb", "", None),
    ]),
}


# --------------------------------------------------------------- SQL lexing --
def split_statements(sql: str):
    out, buf = [], []
    i, n, depth = 0, len(sql), 0
    quote = dollar = None
    line_comment = block_comment = False
    while i < n:
        ch = sql[i]
        nxt = sql[i + 1] if i + 1 < n else ""
        if line_comment:
            buf.append(ch)
            if ch == "\n":
                line_comment = False
            i += 1
            continue
        if block_comment:
            if ch == "*" and nxt == "/":
                buf.append("*/")
                i += 2
                block_comment = False
                continue
            buf.append(ch)
            i += 1
            continue
        if quote:
            buf.append(ch)
            if ch == quote:
                if nxt == quote:
                    buf.append(nxt)
                    i += 2
                    continue
                quote = None
            i += 1
            continue
        if dollar:
            if sql.startswith(dollar, i):
                buf.append(dollar)
                i += len(dollar)
                dollar = None
                continue
            buf.append(ch)
            i += 1
            continue
        if ch == "-" and nxt == "-":
            line_comment = True
            buf.append("--")
            i += 2
            continue
        if ch == "/" and nxt == "*":
            block_comment = True
            buf.append("/*")
            i += 2
            continue
        if ch in ("'", '"'):
            quote = ch
            buf.append(ch)
            i += 1
            continue
        if ch == "$":
            m = re.match(r"\$[A-Za-z_0-9]*\$", sql[i:])
            if m:
                dollar = m.group(0)
                buf.append(dollar)
                i += len(dollar)
                continue
        if ch == "(":
            depth += 1
        elif ch == ")":
            depth = max(0, depth - 1)
        if ch == ";" and depth == 0:
            buf.append(";")
            out.append("".join(buf))
            buf = []
            i += 1
            continue
        buf.append(ch)
        i += 1
    if "".join(buf).strip():
        out.append("".join(buf))
    return [s.strip() for s in out if s and re.sub(r"[\s;-]", "", s.replace("--", ""))]


def strip_leading_comments(stmt: str):
    lines = stmt.split("\n")
    head, idx = [], 0
    for line in lines:
        stripped = line.strip()
        if not stripped:
            idx += 1
            continue
        if stripped.startswith("--"):
            head.append(stripped.lstrip("- ").strip())
            idx += 1
            continue
        break
    return head, "\n".join(lines[idx:])


def split_top_level(body: str):
    """Split on commas that are outside quotes, parentheses and -- comments."""
    parts, buf, depth, quote = [], [], 0, None
    i, n = 0, len(body)
    while i < n:
        ch = body[i]
        if quote:
            buf.append(ch)
            if ch == quote:
                quote = None
            i += 1
            continue
        if ch == "-" and body[i:i + 2] == "--":
            end = body.find("\n", i)
            end = n if end < 0 else end
            buf.append(body[i:end])
            i = end
            continue
        if ch in ("'", '"'):
            quote = ch
        elif ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
        if ch == "," and depth == 0:
            parts.append("".join(buf).strip())
            buf = []
            i += 1
            continue
        buf.append(ch)
        i += 1
    if "".join(buf).strip():
        parts.append("".join(buf).strip())
    return [p for p in parts if p]


def paren_body(text: str, open_index: int):
    """(inside, end_index) for the parenthesised group starting at open_index."""
    if open_index < 0 or open_index >= len(text) or text[open_index] != "(":
        return None, -1
    depth, quote = 0, None
    for i in range(open_index, len(text)):
        ch = text[i]
        if quote:
            if ch == quote:
                quote = None
            continue
        if ch in ("'", '"'):
            quote = ch
        elif ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
            if depth == 0:
                return text[open_index + 1:i], i
    return None, -1


def flatten(text: str, limit: int = 400):
    clean = re.sub(r"\s+", " ", text or "").strip()
    return clean[:limit] + ("…" if len(clean) > limit else "")


# ---------------------------------------------------------------- columns --
def parse_column(name: str, rest: str, source: str, doc: str = ""):
    text = rest.strip().rstrip(",").strip()
    col = {"name": name.strip().strip('"').lower(), "type": "", "notnull": False,
           "default": None, "pk": False, "unique": False, "fk": None, "generated": None,
           "checks": [], "values": [], "doc": doc or None, "source": source}
    m = TYPE_RE.match(text)
    if m and m.group("type"):
        base = flatten(m.group("type"))
        suffix = (m.group("set") or "").replace(" ", "")
        arr = "[]" if (m.group("arr") and ("[" in m.group("arr") or "array" in m.group("arr").lower())) else ""
        tz = flatten(m.group("tz") or "")
        col["type"] = (base + suffix + arr + (" " + tz if tz else "")).strip().lower()
        text = text[m.end():].strip()
    else:
        col["type"] = "?"
        col["unparsed"] = flatten(text, 120)

    low = text.lower()
    col["notnull"] = re.search(r"\bnot\s+null\b", low) is not None
    col["pk"] = re.search(r"\bprimary\s+key\b", low) is not None
    col["unique"] = re.search(r"(?<!\bprimary\s)\bunique\b", low) is not None

    gen = re.search(r"generated\s+(?:always|by\s+(?:default|always))\s+as\s*\(", low)
    if gen:
        body, end = paren_body(text, gen.start() + text[gen.start():].find("(", 0))
        col["generated"] = flatten(body or "")
        if end > 0:
            text = text[:gen.start()] + text[end + 1:]
            low = text.lower()

    ref = re.search(r"\breferences\s+" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)\s*\(\s*([a-z_][a-z0-9_]*)", low)
    if ref:
        target = ref.group(1)
        col["fk"] = f"{'users' if target in ('users', 'accounts') else target}.{ref.group(2)}"

    dflt = re.search(r"(?<![a-z_])default(?![a-z_])", low)
    if dflt and not gen:
        after = text[dflt.end():]
        cut = len(after)
        for kw in MODIFIERS:
            pattern = r"(?<![a-z_])" + r"\s+".join(re.escape(w) for w in kw.split()) + r"(?![a-z_])"
            for mm in re.finditer(pattern, after.lower()):
                if kw == "null" and re.search(r"not\s+null", after[:mm.start()].lower()):
                    continue
                cut = min(cut, mm.start())
        depth = 0
        for idx, ch in enumerate(after[:cut]):
            if ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
            elif ch == "," and depth == 0:
                cut = idx
                break
        value = after[:cut].strip().rstrip(",").strip()
        col["default"] = re.sub(r"\s+", " ", value) or None

    for cm in re.finditer(r"(?<![a-z_])check\s*\(", low):
        body, _ = paren_body(text, cm.start() + text[cm.start():].find("("))
        if not body:
            continue
        expr = flatten(body, 220)
        col["checks"].append(expr)
        enum = re.match(r"^[a-z_][a-z0-9_]*\s+in\s*\((.*)\)$", expr, re.IGNORECASE)
        if enum:
            col["values"] = [v.strip().strip("'") for v in enum.group(1).split(",") if v.strip()]
    if col["pk"]:
        col["notnull"] = True
    return col


def parse_table_body(body: str, source: str):
    cols, table_checks = [], []
    for part in split_top_level(body):
        lines = part.split("\n")
        leading = []
        while lines and not lines[0].strip():
            lines = lines[1:]
        while lines and lines[0].strip().startswith("--"):
            leading.append(lines[0].strip().lstrip("- ").strip())
            lines = lines[1:]
        core = "\n".join(lines).strip()
        if not core:
            continue
        first = re.sub(r"^[\s\"']+", "", core).split("(")[0].strip().lower()
        doc = " ".join(leading)
        trailing = re.search(r"\s--(.*)$", core)
        if trailing:
            core = core[:trailing.start()].strip()
            doc = (doc + " " + trailing.group(1).strip().lstrip("- ").strip()).strip()
        if any(first.startswith(k) for k in CONSTRAINT_STARTS):
            fk = re.search(r"foreign\s+key\s*\(\s*([a-z_][a-z0-9_]*)\s*\)\s*references\s+"
                           + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)\s*\(\s*([a-z_][a-z0-9_]*)", core.lower())
            if fk:
                table_checks.append({"kind": "fk", "column": fk.group(1),
                                     "references": f"{fk.group(2)}.{fk.group(3)}"})
            continue
        m = re.match(r'("(?:[^"]+)"|[a-z_][a-z0-9_]*)\s+(.*)$', core, re.DOTALL | re.IGNORECASE)
        if not m:
            continue
        cols.append(parse_column(m.group(1), m.group(2), source, doc))
    return cols, table_checks


# ------------------------------------------------------- policies (static) --
POLICY_HEAD = re.compile(
    r"create\s+policy\s+(?:if\s+not\s+exists\s+)?(\"[^\"]+\"|[A-Za-z_%$][\w%$.-]*)\s+on\s+"
    + SCHEMA_PREFIX + r"\.([A-Za-z_%$][\w%$.-]*)",
    re.IGNORECASE,
)


def parse_policy(text: str, source: str):
    m = POLICY_HEAD.search(text)
    if not m:
        return None
    name = m.group(1).strip('"')
    table = m.group(2).lower()
    tail = text[m.end():]
    cmd = re.search(r"\bfor\s+(select|insert|update|delete|all)\b", tail, re.IGNORECASE)
    roles = re.search(r"\bto\s+([a-z_,\s]+?)(?=\busing\b|\bwith\b|;|$)", tail, re.IGNORECASE)
    using = re.search(r"(?<![a-z_])using\s*\(", tail, re.IGNORECASE)
    check = re.search(r"with\s+check\s*\(", tail, re.IGNORECASE)

    def grab(match):
        if not match:
            return None
        body, _ = paren_body(tail, match.end() - 1)
        return flatten(body, 300) if body else None

    permission = re.search(r"dashboard_has_permission\(\s*'([a-z_-]+)'", tail, re.IGNORECASE)
    permissions = re.findall(r"'([a-z_-]+)'", (re.search(r"dashboard_has_any_permission\(\s*array\[(.*?)\]", tail, re.IGNORECASE) or [None, ""])[1])
    single = [permission.group(1)] if permission else []
    perms = sorted(set(single + [p for p in permissions if p]))
    return {
        "name": name,
        "table": table,
        "command": cmd.group(1).lower() if cmd else "all",
        "roles": sorted({r.strip() for r in (roles.group(1).split(",") if roles else []) if r.strip()}) or ["public"],
        "using": grab(using),
        "check": grab(check),
        "permission": perms,
        "dashboard": "dashboard_has" in tail.lower() or "is_dashboard_request" in tail.lower(),
        "source": source,
    }


def policy_guard(block_body: str, position: int):
    """The `if … then` a dynamic statement sits inside, if any."""
    before = block_body[max(0, position - 900):position]
    opened = re.findall(r"\bif\s+(.+?)\s+then\b", before, re.IGNORECASE | re.DOTALL)
    closed = len(re.findall(r"\bend\s+if\b", before, re.IGNORECASE))
    if not opened or len(opened) <= closed:
        return None
    return flatten(opened[-1], 90)


def dynamic_policies(sql: str, source: str):
    """Expand `do $$ ... execute format('create policy ...') ... $$` blocks.

    Most of this project's RLS is written that way: 004 loops over a table ->
    menu-permission list and issues four policies per table, and 031 builds the
    forum's policies inside `execute $sql$ ... $sql$`. Reading the loop headers
    and substituting `%I`/`%L` is what lets the map say which menu unlocks which
    table instead of guessing from a policy name.
    """
    found = []
    for block in re.finditer(r"do\s+(\$[A-Za-z_0-9]*\$)(.*?)\1", sql, re.IGNORECASE | re.DOTALL):
        body = block.group(2)
        contexts = loop_contexts(body) or [{}]
        for stmt in execute_statements(body):
            if "policy" not in stmt["template"].lower():
                continue
            guard = policy_guard(body, stmt["offset"] + block.start())
            offset = stmt["offset"]
            for row in contexts:
                resolved = substitute(stmt["template"], stmt["args"], row)
                if "%" in resolved:      # a placeholder we could not resolve
                    continue
                entry = parse_policy(resolved, source)
                if entry:
                    entry["via"] = "dynamic"
                    entry["offset"] = offset
                    if guard:
                        entry["guard"] = guard
                    found.append(entry)
                elif re.search(r"drop\s+policy", resolved, re.IGNORECASE):
                    dm = re.search(r"drop\s+policy\s+(?:if\s+exists\s+)?(?:\"?([A-Za-z_][\w-]*)\"?|'([A-Za-z_][\w-]*)')\s+on\s+"
                                   + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", resolved, re.IGNORECASE)
                    if dm:
                        found.append({"name": (dm.group(1) or dm.group(2) or "").lower(),
                                      "table": dm.group(3).lower(), "command": None, "dropped": True, "roles": [],
                                      "using": None, "check": None, "permission": [],
                                      "dashboard": True, "source": source, "via": "dynamic-drop",
                                      "offset": offset})
    return found


def execute_statements(body: str):
    """Every `execute <sql>` inside a block, as (template, args)."""
    out = []
    for m in re.finditer(r"execute\s+format\s*\(", body, re.IGNORECASE):
        args_text, _ = paren_body(body, body.find("(", m.end() - 1))
        if not args_text:
            continue
        parts = split_top_level(args_text)
        if not parts or not parts[0].startswith("'"):
            continue
        out.append({"template": parts[0][1:-1].replace("''", "'"), "args": parts[1:], "offset": m.start()})
    for m in re.finditer(r"execute\s+(\$[A-Za-z_0-9]*\$)(.*?)\1", body, re.IGNORECASE | re.DOTALL):
        out.append({"template": m.group(2).strip(), "args": [], "offset": m.start()})
    for m in re.finditer(r"execute\s+(?!format)('(?:[^']|'')*')\s*[;\n]", body, re.IGNORECASE):
        out.append({"template": m.group(1)[1:-1].replace("''", "'"), "args": [], "offset": m.start()})
    return out


def loop_contexts(body: str):
    rows = []
    for foreach in re.finditer(r"foreach\s+(\w+)\s+in\s+array\s+array\s*\[(.*?)\]\s*loop", body, re.IGNORECASE | re.DOTALL):
        var, items = foreach.group(1), re.findall(r"'([^']+)'", foreach.group(2))
        for item in items:
            rows.append({var: item})
    for loop in re.finditer(r"for\s+(\w+)\s+in\b(.*?)loop", body, re.IGNORECASE | re.DOTALL):
        rec = loop.group(1)
        values = re.findall(r"\(([^()]*)\)", loop.group(2))
        cols_match = re.search(r"as\s+(\w+)\s*\(([^)]*)\)", loop.group(2), re.IGNORECASE)
        if not cols_match:
            continue
        cols = [c.strip() for c in cols_match.group(2).split(",")]
        for tup in values:
            parts = re.findall(r"'([^']*)'|([a-z0-9_]+)", tup)
            vals = [a or b for a, b in parts][:len(cols)]
            if len(vals) == len(cols):
                rows.append({f"{rec}.{c}": v for c, v in zip(cols, vals)})
    return rows


def substitute(template: str, args, row: dict):
    """Fill %I/%L/%s the way format() would, using loop rows for item.col."""
    parts = re.split(r"(%[ILs])", template)
    out, idx = [], 0
    for part in parts:
        if part in ("%I", "%L", "%s"):
            if idx < len(args):
                raw = str(args[idx]).strip()
                value = resolve_arg(raw, row)
                out.append(f"'{value}'" if part == "%L" else value)
                idx += 1
            else:
                out.append(part)
        else:
            out.append(part)
    return "".join(out)


def resolve_arg(raw: str, row: dict):
    raw = raw.strip()
    concat = re.findall(r"([A-Za-z_][\w.]*|'[^']*')(\s*\|\|\s*'([^']*)')?", raw)
    if not concat:
        return raw
    value = ""
    for token, suffix, suffix_value in concat:
        if token.startswith("'"):
            value += token.strip("'")
        elif "." in token or token in row:
            value += str(row.get(token, ""))
        else:
            value += token
        if suffix and suffix_value:
            value += suffix_value
    return value


# ------------------------------------------------------------------ state --
def new_state():
    return {"tables": {}, "views": {}, "functions": {}, "sources": [], "sql_texts": {},
            "dropped": [], "dropped_names": {}, "menu_keys": [], "menu_keys_source": None}


def table_record(state, name, source, header_comments=()):
    name = name.lower()
    if name not in state["tables"]:
        purpose = next((line for line in header_comments if len(line) > 30), None)
        state["tables"][name] = {
            "name": name,
            "label": humanise(name),
            "domain": domain_of(name),
            "columns": [],
            "indexes": [],
            "policies": [],
            "policy_map": {},
            "grants": [],
            "triggers": [],
            "constraints": [],
            "rpc": [],
            "created_in": source,
            "modified_in": [],
            "rls": False,
            "purpose": purpose,
            "doc": None,
            "referenced_by": [],
        }
    return state["tables"][name]


def domain_of(name: str):
    for keys, domain in DOMAIN_RULES:
        if any(k in name for k in keys):
            return domain
    return "system"


def process(state, rel, sql):
    source = os.path.basename(rel)
    legacy = bool(re.search(r"LEGACY Supabase|Do NOT run this migration", sql))
    for stmt in split_statements(sql):
        header, body = strip_leading_comments(stmt)
        low = body.lower().strip()
        if not low:
            continue

        m = re.match(r"create\s+(?:unlogged\s+|temp\s+|temporary\s+)?table\s+(?:if\s+not\s+exists\s+)?"
                     + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", low)
        if m:
            rec = table_record(state, m.group(1), source, header)
            block, _ = paren_body(body, m.end() + body[m.end():].find("("))
            if block:
                cols, checks = parse_table_body(block, source)
                for col in cols:
                    if not any(c["name"] == col["name"] for c in rec["columns"]):
                        rec["columns"].append(col)
                rec["constraints"].extend(checks)
                pk = re.search(r"primary\s+key\s*\(([^)]*)\)", block, re.IGNORECASE)
                if pk:
                    for cname in [c.strip() for c in pk.group(1).split(",")]:
                        for col in rec["columns"]:
                            if col["name"] == cname.lower():
                                col["pk"] = True
            continue

        m = re.match(r"alter\s+table\s+(?:if\s+exists\s+)?" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", low)
        if m:
            rec = table_record(state, m.group(1), source)
            rest = body[m.end():].strip().rstrip(";").lower()
            if source != rec["created_in"] and source not in rec["modified_in"]:
                rec["modified_in"].append(source)
            if re.search(r"enable\s+row\s+level\s+security", rest):
                rec["rls"] = True
            if re.search(r"disable\s+row\s+level\s+security", rest):
                rec["rls"] = False
            add = re.search(r"add\s+column\s+(?:if\s+not\s+exists\s+)?(\"?[a-z_][a-z0-9_]*\"?)\s+(.*)$",
                            body[m.end():].strip().rstrip(";"), re.DOTALL | re.IGNORECASE)
            if add and not any(c["name"] == add.group(1).strip('"').lower() for c in rec["columns"]):
                rec["columns"].append(parse_column(add.group(1), add.group(2), source))
            for chg in re.finditer(r"alter\s+column\s+([a-z_][a-z0-9_]*)\s+(set|drop)\s+(default|not\s+null|null)", rest):
                col = next((c for c in rec["columns"] if c["name"] == chg.group(1)), None)
                if not col:
                    continue
                if chg.group(3) == "default":
                    tail = rest[chg.end():].split(",")[0].strip()
                    col["default"] = tail if chg.group(2) == "set" else None
                elif chg.group(3).startswith("not"):
                    col["notnull"] = chg.group(2) == "set"
                elif chg.group(3) == "null":
                    col["notnull"] = chg.group(2) != "set"
            if "type" in rest:
                for chg in re.finditer(r"alter\s+column\s+([a-z_][a-z0-9_]*)\s+(?:\s+type\s+)([a-z_ ]+)", rest):
                    col = next((c for c in rec["columns"] if c["name"] == chg.group(1)), None)
                    if col:
                        col["type"] = chg.group(2).strip()
            continue

        m = re.match(r"create\s+(?:unique\s+)?index\s+(?:if\s+not\s+exists\s+)?([a-z_][a-z0-9_]*)\s+on\s+"
                     + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", low)
        if m:
            rec = state["tables"].get(m.group(2))
            if rec:
                tail = body[m.end():]
                where = re.search(r"\bwhere\b", tail, re.IGNORECASE)
                cut = where.start() if where else len(tail)
                rec["indexes"].append({
                    "name": m.group(1),
                    "unique": "unique" in low[:low.find("index")],
                    "definition": flatten(tail[:cut]),
                    "where": flatten(tail[where.end():]) if where else None,
                })
            continue

        m = re.match(r"create\s+(?:or\s+replace\s+)?(?:materialized\s+)?view\s+" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", low)
        if m:
            name = m.group(1)
            select = re.sub(r"(?is)^.*?\bas\b", "", body, count=1)
            froms = re.findall(r"(?:from|join)\s+" + SCHEMA_PREFIX + r"\.?([a-z_][a-z0-9_]*)", select.lower())
            qualified = re.findall(SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", select.lower())
            aliased = re.findall(r"(?:from|join)\s+" + SCHEMA_PREFIX + r"\.?([a-z_][a-z0-9_]*)\s+(?:as\s+)?([a-z][a-z0-9_]*)", select.lower())
            state["views"][name] = {
                "name": name,
                "label": humanise(name),
                "domain": domain_of(name),
                "source": source,
                "reads": sorted({t for t in froms + qualified if t != name}),
                "aliases": {a: t for t, a in aliased if a not in SQL_WORDS and a != t},
                "sql": flatten(select, 700),
                "doc": None,
            }
            continue

        m = re.match(r"grant\s+([a-z,\s]+?)\s+on\s+(table|function|view|all\s+tables)?\s*(.*)$", low, re.DOTALL)
        if m:
            privs = [p.strip() for p in m.group(1).split(",") if p.strip()]
            kind = (m.group(2) or "table").strip()
            tail = m.group(3)
            grantees_match = re.search(r"to\s+([a-z_,\s]+?)(?:\s+with\b|$)", tail, re.IGNORECASE)
            grantees = [g.strip() for g in grantees_match.group(1).split(",")] if grantees_match else []
            grantees = [g for g in grantees if g in ("anon", "authenticated", "service_role", "public")]
            for obj in re.findall(SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", tail):
                if kind.startswith("function"):
                    fn = state["functions"].get(obj)
                    if fn:
                        fn["execute"] = sorted(set((fn.get("execute") or []) + grantees))
                    continue
                bucket = state["views"].get(obj) or state["tables"].get(obj)
                if not bucket:
                    continue
                for gname in grantees:
                    for priv in privs:
                        entry = {"grantee": gname, "privilege": priv, "source": source}
                        if entry not in bucket["grants"]:
                            bucket["grants"].append(entry)
            continue

        if re.search(r"function\s+" + SCHEMA_PREFIX + r"\.dashboard_valid_permissions\s*\(", low):
            body_block = re.search(r"as\s+\$\$(.*?)\$\$", body, re.DOTALL | re.IGNORECASE)
            if body_block:
                inner = body_block.group(1)
                keys, seen = [], set(state["menu_keys"])
                for arr in re.findall(r"array\[([^\]]*)\]", inner, re.DOTALL):
                    for key in re.findall(r"'([a-z0-9-]+)'", arr):
                        if key not in seen:
                            seen.add(key)
                            keys.append(key)
                for append in re.findall(r"array_append\([^,]+,\s*'([a-z0-9-]+)'\)", inner, re.IGNORECASE):
                    if append not in seen:
                        seen.add(append)
                        keys.append(append)
                state["menu_keys"] += keys
                state["menu_keys_source"] = source
            continue

        m = re.match(r"create\s+(?:or\s+replace\s+)?function\s+" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", low)
        if m:
            name = m.group(1)
            open_index = body.find("(", m.end() + len(SCHEMA_PREFIX))
            if open_index < 0:
                open_index = body.find("(", body.lower().find("function"))
            args, end = paren_body(body, open_index)
            rest = body[end + 1:] if end > 0 else body
            returns = re.search(r"returns\s+(?:table\s*\(|setof\s+)?([a-z_][a-z0-9_.]*(?:\s*\([^)]*\))?)", rest, re.IGNORECASE)
            security = re.search(r"security\s+(definer|invoker)", rest, re.IGNORECASE)
            language = re.search(r"language\s+([a-z_]+)", rest, re.IGNORECASE)
            body_start = body.lower().find("$$", m.end())
            fn_body = ""
            if body_start >= 0:
                close = body.find("$$", body_start + 2)
                fn_body = body[body_start + 2:close if close > 0 else len(body)]
            state["functions"][name] = {
                "name": name,
                "touches": sorted({t for t in re.findall(SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", fn_body.lower())
                                   if t != name}),
                "writes": sorted({t for t in re.findall(r"(?:insert\s+into|update|delete\s+from)\s+" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", fn_body.lower())}),
                "args": flatten(args or ""),
                "returns": flatten(returns.group(1), 60) if returns else None,
                "security": security.group(1).lower() if security else "invoker",
                "language": language.group(1) if language else "sql",
                "execute": [],
                "source": source,
                "purpose": next((line for line in header if len(line) > 25), None),
                "doc": None,
            }
            continue

        m = re.match(r"create\s+(?:or\s+replace\s+)?trigger\s+([a-z_][a-z0-9_]*)\s+(.*?)\s+on\s+"
                     + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", body, re.IGNORECASE | re.DOTALL)
        if m:
            rec = state["tables"].get(m.group(3).lower())
            fn = re.search(r"execute\s+(?:function|procedure)\s+" + SCHEMA_PREFIX + r"\.?([a-z_][a-z0-9_]*)", m.group(2) + body[m.end():], re.IGNORECASE)
            timing = re.search(r"\b(before|after|instead\s+of)\s+(insert|update|delete|truncate|select)", body, re.IGNORECASE)
            each = re.search(r"for\s+each\s+(row|statement)", body, re.IGNORECASE)
            if rec:
                rec["triggers"].append({
                    "name": m.group(1),
                    "when": re.sub(r"\s+", " ", timing.group(0)).lower() if timing else None,
                    "events": sorted({e.lower() for e in re.findall(r"\b(?:before|after|or)\s+(insert|update|delete)\b", body, re.IGNORECASE)}),
                    "each": each.group(1).lower() if each else "statement",
                    "function": fn.group(1) if fn else None,
                    "source": source,
                })
            continue

        m = re.match(r"comment\s+on\s+(table|column|view|function)\s+" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)(?:\s*\(\s*([a-z_][a-z0-9_]*)\s*\))?\s+is\s+'(.*)'\s*;?\s*$",
                     body, re.IGNORECASE | re.DOTALL)
        if m:
            kind, obj, column, text = m.group(1).lower(), m.group(2), m.group(3), re.sub(r"''", "'", m.group(4)).strip()
            text = text.strip("'").strip()
            if kind == "column" and obj in state["tables"]:
                for col in state["tables"][obj]["columns"]:
                    if col["name"] == column.lower():
                        col["doc"] = text
                        col["documented_in"] = source
            elif kind == "table" and obj in state["tables"]:
                state["tables"][obj]["doc"] = text
            elif kind == "view" and obj in state["views"]:
                state["views"][obj]["doc"] = text
            elif kind == "function" and obj in state["functions"]:
                state["functions"][obj]["doc"] = text
            continue

        m = re.match(r"insert\s+into\s+storage\.buckets\s*\((.*?)\)\s*values\s*\((.*?)\)", low, re.DOTALL)
        if m:
            values = [v.strip().strip("'") for v in split_top_level(m.group(2))]
            bucket_id = values[0] if values else None
            if bucket_id:
                rec = state["tables"].get("objects")
                if rec is not None:
                    limit = next((int(v) for v in values if v.isdigit() and int(v) > 1024), None)
                    rec.setdefault("buckets", []).append({
                        "id": bucket_id,
                        "public": "true" in values,
                        "file_size_limit": limit,
                        "mime": sorted({mm for mm in re.findall(r"([a-z+/-]+/[a-z+.-]+)", " ".join(values))}),
                        "source": source,
                    })
            continue

        m = re.match(r"drop\s+table\s+(?:if\s+exists\s+)?" + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", low)
        if m and m.group(1) in state["tables"]:
            state["tables"][m.group(1)]["dropped_in"] = source

    # RLS lives in two places (plain statements and dynamic blocks), and every
    # file starts its policies with `drop policy if exists`. Applying the events
    # in order means the map ends up holding the policies the database would
    # actually have after this file runs — including 004 retiring the broad
    # compatibility policy that schema.sql created.
    for entry in policies_from_text(sql, source):
        rec = state["tables"].get(entry["table"])
        entry.pop("offset", None)
        if not rec:
            continue
        if entry.get("dropped"):
            existing = rec["policy_map"].pop(entry["name"], None)
            if existing:
                state["dropped"].append(existing)
            state["dropped_names"].setdefault(entry["table"], set()).add(entry["name"])
            continue
        entry.pop("dropped", None)
        rec["policy_map"][entry["name"]] = entry
    if legacy:
        state["sources_legacy"].append(rel)


def policies_from_text(sql: str, source: str):
    found = []
    for m in POLICY_HEAD.finditer(sql):
        tail = sql[m.end():m.end() + 1200]
        stop = re.search(r";|\$\$|\$[a-z_]+\$", tail)
        entry = parse_policy(sql[m.start():m.end()] + (tail[:stop.start()] if stop else tail), source)
        if entry:
            entry["offset"] = m.start()
            found.append(entry)
    for dm in re.finditer(r"drop\s+policy\s+(?:if\s+exists\s+)?(?:\"([^\"]+)\"|'([^']+)'|([A-Za-z_][A-Za-z0-9_]*))\s+on\s+"
                         + SCHEMA_PREFIX + r"\.([a-z_][a-z0-9_]*)", sql, re.IGNORECASE):
        found.append({"name": (dm.group(1) or dm.group(2) or dm.group(3) or "").lower(),
                      "table": dm.group(4).lower(), "command": None, "dropped": True, "roles": [],
                      "using": None, "check": None, "permission": [], "dashboard": True,
                      "source": source, "via": "static", "offset": dm.start()})

    for entry in dynamic_policies(sql, source):
        if any(e["table"] == entry["table"] and e["name"] == entry["name"]
               and e.get("command") == entry.get("command") and bool(e.get("dropped")) == bool(entry.get("dropped"))
               for e in found):
            continue
        found.append(entry)
    found.sort(key=lambda e: e.get("offset", 0))
    out = []
    for entry in found:
        if not entry.get("dropped"):
            entry.pop("dropped", None)
        out.append(entry)
    return out


def fold_managed(state):
    for name, (domain, qualified, purpose, cols) in MANAGED_TABLES.items():
        rec = table_record(state, name, "(supabase-managed)")
        rec["domain"] = domain
        rec["managed"] = qualified
        rec["purpose"] = purpose
        if len(rec["columns"]) < len(cols):
            rec["columns"] = [{
                "name": cname, "type": ctype, "pk": "primary" in cflag,
                "notnull": "primary" in cflag, "default": None, "fk": None,
                "generated": None, "checks": [], "values": [], "doc": cdoc,
                "source": "(supabase-managed)",
            } for cname, ctype, cflag, cdoc in cols]


def config_table_map():
    """route key -> table name, straight out of the dashboard's own config.js."""
    path = os.path.join(REPO, DASHBOARD_DIR, "config.js")
    mapping = {}
    if not os.path.isfile(path):
        return mapping
    text = open(path, encoding="utf-8").read()
    block = re.search(r"tables:\s*Object\.freeze\(\{(.*?)\}\s*\)", text, re.DOTALL)
    if block:
        for key, table in re.findall(r"([a-zA-Z_][\w]*)\s*:\s*'([^']+)'", block.group(1)):
            mapping[table] = key
    routes = re.findall(r"id:\s*'([a-z-]+)'[^\n]*", text)
    return {"tables": mapping, "routes": routes}


def usage(state, sql_texts=None):
    dash_dir = os.path.join(REPO, DASHBOARD_DIR)
    keys = config_table_map()
    dash, app, texts = {}, {}, {}
    if os.path.isdir(dash_dir):
        for fname in sorted(os.listdir(dash_dir)):
            # The map's own files mention every table; counting them would make
            # the map claim that schema.js is a screen that edits profiles.
            if not fname.endswith(".js") or fname in ("schema-catalog.js", "schema-access.js", "schema.js"):
                continue
            text = open(os.path.join(dash_dir, fname), encoding="utf-8").read()
            texts[f"assets/js/{fname}"] = text
            for name in state["tables"]:
                if re.search(r"['\"`]" + re.escape(name) + r"['\"`]", text):
                    dash.setdefault(name, set()).add(f"assets/js/{fname}")
                key = keys["tables"].get(name)
                if key and re.search(r"['\"]" + re.escape(key) + r"['\"]", text):
                    dash.setdefault(name, set()).add(f"assets/js/{fname}")
    for rel, text in (sql_texts or {}).items():
        texts[rel] = text
    if os.path.isdir(os.path.join(REPO, APP_DIR)):
        for dirpath, _dirs, names in os.walk(os.path.join(REPO, APP_DIR)):
            if "/assets/" in dirpath:
                continue
            for fname in names:
                if not fname.endswith(".kt"):
                    continue
                text = open(os.path.join(dirpath, fname), encoding="utf-8", errors="ignore").read()
                texts[os.path.relpath(os.path.join(dirpath, fname), os.path.join(REPO, "app", "src", "main"))] = text
                for name in state["tables"]:
                    if re.search(r'"' + re.escape(name) + r'"', text):
                        app.setdefault(name, set()).add(os.path.relpath(os.path.join(dirpath, fname), os.path.join(REPO, "app", "src", "main")))
    for name, rec in state["tables"].items():
        rec["dashboard"] = sorted(dash.get(name, []))[:8]
        rec["app"] = sorted(app.get(name, []))[:8]
        # Which dashboard screen owns this table, inferred from the view file that
        # references it: assets/js/forum.js renders route "forum".
        owned = [file for file in rec["dashboard"] if os.path.basename(file) not in CROSS_CUTTING]
        rec["screens"] = sorted({route for file in owned
                                 for route in keys["routes"]
                                 if file == f"assets/js/{route}.js"})
        rec["cross_cutting"] = sorted({os.path.basename(file) for file in rec["dashboard"]
                                       if os.path.basename(file) in CROSS_CUTTING})
        # A `status` column with no CHECK constraint still has a vocabulary: it is
        # whatever the dashboard and the app assign. That difference is the answer
        # to "is a deleted reply really deleted?", so it is recorded apart from what
        # the database enforces (values) as values_observed.
        column = next((c for c in rec["columns"] if c["name"] in ("status", "state", "visibility", "action", "outcome")), None)
        if column is not None:
            sources = list(rec["dashboard"]) + list(rec["app"]) + [
                rel for rel in (sql_texts or {})
                if rel.endswith(".sql") and re.search(r"\b" + re.escape(name) + r"\b", sql_texts[rel])]
            mentions = [file for file in sources if file in texts]
            observed = set(column.get("values") or [])
            quote = "['" + chr(34) + "]"
            assignment = re.compile(r"\b" + column["name"] + r"\s*(?:===?|!==?|[:=])\s*" + quote + r"([A-Za-z_][A-Za-z0-9_-]{1,24})" + quote)
            in_list = re.compile(r"\b" + column["name"] + r"\s+in\s*\(([^)]*)\)", re.IGNORECASE)
            comment_line = re.compile(r"^\s*(?://|\*|--|#(?!!))\s*(.*)$")
            for file in mentions:
                text = texts[file]
                # Only assignments written near the table's own name: a dashboard file
                # touches several tables, and "status = 'Unpublish'" for one is not a
                # rule for the others.
                # The dashboard usually names a table through NC_CONFIG.tables.<key>
                # rather than the literal, so both spellings count as a mention.
                spellings = [name] + ([keys["tables"][name]] if name in keys["tables"] else [])
                windows = [m.start() for word in spellings for m in re.finditer(r"\b" + re.escape(word) + r"\b", text)]
                for pattern in (assignment, in_list):
                    for match in pattern.finditer(text):
                        if any(abs(match.start() - spot) < 700 for spot in windows) or not windows:
                            observed.update(v.strip().strip("'").strip('"') for v in match.group(1).split(","))
                # A rule written only in a comment is still the rule: forum.js states
                # "Hiding is `status = 'Unpublish'`" in its header, far from the call.
                for line in text.split("\n"):
                    stated = comment_line.match(line)
                    if not stated:
                        continue
                    for match in assignment.finditer(stated.group(1)):
                        observed.add(match.group(1))
            column["values_observed"] = sorted(v for v in observed if v and v.lower() not in STATUS_NOISE)[:12]

            # Values assigned in the migrations themselves, kept apart from the
            # code's vocabulary: `status = 'Deleted'` inside 057 is a rule about
            # this table, while a JS file that touches four tables proves less.
            in_sql = set()
            for rel in [f for f in mentions if f.endswith(".sql")]:
                text = texts[rel]
                spots = [m.start() for m in re.finditer(r"\b" + re.escape(name) + r"\b", text)]
                for match in assignment.finditer(text):
                    if any(abs(match.start() - spot) < 400 for spot in spots):
                        in_sql.add(match.group(1))
            column["values_sql"] = sorted(in_sql)[:12]


def decorate(state):
    for name, fn in state["functions"].items():
        for table in fn.get("touches") or []:
            rec = state["tables"].get(table)
            if rec is not None:
                rec["rpc"].append({
                    "name": name,
                    "writes": table in (fn.get("writes") or []),
                    "security": fn["security"],
                    "args": flatten(fn["args"], 90),
                    "source": fn["source"],
                })
    for rec in state["tables"].values():
        names = [c["name"] for c in rec["columns"]]
        pk = next((c for c in rec["columns"] if c["pk"]), None)
        rec["primary_key"] = pk["name"] if pk else ("id" if "id" in names else None)
        rec["soft_delete"] = next((c for c in ("deleted_at", "removed_at", "hidden_at", "archived_at") if c in names), None)
        rec["status_column"] = next((c for c in ("status", "state", "visibility", "resolution") if c in names), None)
        rec["title_column"] = next((c for c in ("title", "label", "name", "question", "note", "reason", "message", "key", "lang") if c in names), None)
        rec["column_count"] = len(rec["columns"])
        rec["policies"] = sorted(rec.pop("policy_map").values(), key=lambda p: (p["command"] or "", p["name"]))
        live = rec["policies"]
        dashboard = [p for p in live if p["dashboard"]]
        rec["dashboard_read"] = any(p["command"] in ("select", "all") for p in dashboard)
        rec["dashboard_write"] = sorted({p["command"] for p in dashboard if p["command"] in ("insert", "update", "delete", "all")})
        rec["permission"] = sorted({perm for p in dashboard for perm in (p.get("permission") or []) if perm}) or None
        rec["public_read"] = any(p["command"] in ("select", "all") and "anon" in p["roles"] and not p["dashboard"] for p in live)
        rec["public_write"] = sorted({p["command"] for p in live
                                      if not p["dashboard"] and p["command"] in ("insert", "update", "delete", "all")})
        stamp = rec["soft_delete"]
        status_col = next((c for c in rec["columns"] if c["name"] in ("status", "state", "visibility")), None)
        declared = (status_col or {}).get("values") or []
        pool = (declared or []) + ((status_col or {}).get("values_sql") or [])
        if not declared:
            pool += (status_col or {}).get("values_observed") or []
        hidden_words = [v for v in dict.fromkeys(pool)
                        if re.search(r"(?i)delet|unpubl|hidden|remov|archiv|spam|trash", v)]
        if stamp:
            rec["delete_style"] = {"kind": "timestamp", "column": stamp,
                                   "note": f"a row is hidden by setting {stamp}; nothing is removed"}
        elif hidden_words:
            rec["delete_style"] = {"kind": "status", "column": status_col["name"], "values": hidden_words,
                                   "note": "a hidden row is " + status_col["name"] + " = "
                                           + " or ".join("'" + value + "'" for value in hidden_words)
                                           + " — the row stays in the table"}
        elif "delete" in rec["dashboard_write"] or "delete" in rec["public_write"]:
            rec["delete_style"] = {"kind": "hard", "column": None, "values": [],
                                   "note": "a delete policy really removes the row; there is no flag to undo it"}
        else:
            rec["delete_style"] = None
        if rec["policies"]:
            rec["access_mode"] = "rls"
        elif rec["rls"]:
            rec["access_mode"] = "rpc-only"
        else:
            rec["access_mode"] = "managed" if rec.get("managed") else "unprotected"
        rec["rpc"] = sorted(rec["rpc"], key=lambda r: (not r["writes"], r["name"]))
        for policy in rec["policies"]:
            policy["dynamic"] = policy.pop("via", None) == "dynamic"
        for col in rec["columns"]:
            col["protected"] = bool(
                col["name"] in PROTECTED_COLUMNS
                or col["generated"]
                or col["name"] == rec["primary_key"]
                or (col["default"] and "now()" in col["default"] and col["name"] in ("created_at", "updated_at", "last_seen_at"))
            )
            col["kind"] = column_kind(col, rec)
    for rec in state["views"].values():
        rec["domain"] = domain_of(rec["name"])


def column_kind(col, table):
    name = col["name"]
    if col["pk"]:
        return "key"
    if col["fk"]:
        return "reference"
    if name in ("created_at", "updated_at", "last_seen_at", "locked_until", "deleted_at", "hidden_at"):
        return "timestamp"
    if col["values"]:
        return "enum"
    if name in ("status", "state", "visibility", "resolution", "reason", "kind", "content_type", "action"):
        return "state"
    if col["type"].startswith(("json", "text[]", "int[]", "boolean")):
        return col["type"].startswith("boolean") and "flag" or "structure"
    if name in ("image", "image_url", "avatar_url", "audio_url", "file_url", "url", "cover", "pdf_url"):
        return "link"
    if name in ("content", "body", "note", "description", "answer", "excerpt", "meta", "payload"):
        return "long text"
    return "value"


def humanise(name: str) -> str:
    words = name.replace("_", " ").strip()
    return (words[:1].upper() + words[1:])


def build(extra_sql=()):
    state = new_state()
    state["sources_legacy"] = []
    fold_managed(state)
    files = [(SCHEMA_FILE, os.path.join(REPO, SCHEMA_FILE))]
    mdir = os.path.join(REPO, MIGRATION_DIR)
    if os.path.isdir(mdir):
        for name in sorted(os.listdir(mdir)):
            if name.endswith(".sql"):
                files.append((f"{MIGRATION_DIR}/{name}", os.path.join(mdir, name)))
    files += [(rel, os.path.join(REPO, rel)) for rel in extra_sql]
    digest = hashlib.sha256()
    for rel, path in files:
        if not os.path.isfile(path):
            continue
        state["sources"].append(rel)
        text = open(path, encoding="utf-8").read()
        state["sql_texts"][rel] = text
        digest.update(rel.encode())
        digest.update(text.encode())
        process(state, rel, text)
    state["revision"] = digest.hexdigest()[:12]
    for name, rec in state["tables"].items():
        for col in rec["columns"]:
            if not col["fk"]:
                continue
            target = col["fk"].split(".")[0]
            if target in state["tables"] and target != name:
                state["tables"][target]["referenced_by"].append(f"{name}.{col['name']}")
        rec["referenced_by"] = sorted(set(rec["referenced_by"]))
    views = list(state["views"].values())
    names = set(state["tables"])
    for view in views:
        view["reads"] = [t for t in view["reads"] if t in names]
        view["helpers"] = [t for t in view["reads"] if t not in names]
    usage(state, state["sql_texts"])
    decorate(state)

    allowed = set(state["menu_keys"])
    gateways = {}
    for rec in state["tables"].values():
        for policy in rec["policies"]:
            for key in policy["permission"]:
                gateways.setdefault(key, set()).add(rec["name"])
    unknown = sorted({key for keys in (p["permission"] for r in state["tables"].values() for p in r["policies"])
                      for key in keys if key not in allowed})
    tables = sorted(state["tables"].values(), key=lambda r: (DOMAIN_ORDER.index(r["domain"]), r["name"]))
    for rec in tables:
        rec["purpose"] = rec["doc"] or rec["purpose"] or summarize(rec)
    domain_labels = [{"id": i, "label": l, "icon": ic, "description": d} for i, l, ic, d in DOMAINS]
    used = {r["domain"] for r in tables} | {r["domain"] for r in state["views"].values()}
    return {
        "generator": "schema/build_database_map.py",
        "revision": state["revision"],
        "note": "Generated from backend/supabase/schema.sql and backend/supabase/migrations/*.sql. Do not edit by hand.",
        "sources": state["sources"],
        "legacy_sources": state["sources_legacy"],
        "domains": [d for d in domain_labels if d["id"] in used],
        "stats": {
            "tables": len(tables),
            "views": len(state["views"]),
            "functions": len(state["functions"]),
            "columns": sum(len(r["columns"]) for r in tables),
            "policies": sum(len(r["policies"]) for r in tables),
            "migrations": len([s for s in state["sources"] if "/migrations/" in s]),
        },
        "menu_keys": state["menu_keys"],
        "menu_keys_source": state["menu_keys_source"],
        "permission_gateways": {k: sorted(v) for k, v in sorted(gateways.items())},
        "ungratable_permissions": unknown,
        "tables": tables,
        "views": sorted(views, key=lambda r: r["name"]),
        "functions": sorted(state["functions"].values(), key=lambda r: r["name"]),
    }


def summarize(rec) -> str:
    bits = []
    if rec["rls"]:
        bits.append("row level security on")
    if rec["dashboard_read"] or rec["dashboard_write"]:
        access = ["read"] + [w for w in rec["dashboard_write"] if w != "read"]
        bits.append("dashboard " + "/".join(access) + (" (needs " + ", ".join(rec["permission"]) + ")" if rec["permission"] else ""))
    if rec["public_write"]:
        bits.append("app roles may " + ", ".join(rec["public_write"]))
    if rec["public_read"]:
        bits.append("publicly readable")
    if rec["access_mode"] == "rpc-only":
        owner = ", ".join(f"{r['name']}()" for r in rec["rpc"][:3])
        bits.append("no direct REST policies: only the security-definer functions touch it"
                    + (f" ({owner})" if owner else ""))
    elif rec["access_mode"] == "managed":
        bits.append("created and owned by Supabase, not by this project")
    elif not bits:
        bits.append("no policy in the tracked SQL — compare with the live table")
    return ", ".join(bits).capitalize() + "."


ACCESS_KEYS = ("policies", "grants", "access_mode", "permission", "dashboard_read",
               "dashboard_write", "public_read", "public_write", "screens", "delete_style",
               "rpc", "buckets", "primary_key", "column_count", "created_in", "managed")


def access_view(catalog) -> dict:
    """Only the access half of the map, for pages that already render fields.

    `schema-catalog.js` carries fields, types and comments; `schema-access.js`
    carries what the RLS policies and menu permissions decide, which is the part
    the dashboard's Database page has no other source for. Keeping one generator
    for both stops the two views disagreeing about a policy.
    """
    return {
        "revision": catalog["revision"],
        "generator": catalog["generator"],
        "note": "Access half of the database map. Generated; do not edit by hand.",
        "menu_keys": catalog["menu_keys"],
        "permission_gateways": catalog["permission_gateways"],
        "ungratable_permissions": catalog["ungratable_permissions"],
        "stats": catalog["stats"],
        "tables": [{**{k: t.get(k) for k in ACCESS_KEYS}, "name": t["name"], "label": t["label"],
                    "domain": t["domain"], "kind": "table"}
                   for t in catalog["tables"]] + [{
            "name": view["name"], "label": view["label"], "domain": view["domain"], "kind": "view",
            "policies": [], "grants": [], "rpc": [], "screens": [], "delete_style": None,
            "access_mode": "view", "permission": None, "dashboard_read": False, "dashboard_write": [],
            "public_read": True, "public_write": [], "primary_key": None,
            "column_count": len(view.get("columns") or []), "created_in": view["source"],
            "reads": view.get("reads") or [],
        } for view in catalog["views"]],
    }


def render(catalog: dict, access: bool = False) -> str:
    payload = json.dumps(access_view(catalog) if access else catalog,
                         ensure_ascii=False, separators=(",", ":"), indent=None)
    return (
        "/* Generated by schema/build_database_map.py — do not edit by hand.\n"
        " * Rebuild with:  python3 schema/build_database_map.py\n"
        " * The Pages workflow runs the same script with --check, so a table that\n"
        " * changes without a rebuild fails the deploy instead of going stale here.\n"
        + (" */\nwindow.NC_SCHEMA_ACCESS = " if access else " */\nwindow.NC_SCHEMA_MAP = ")
        + payload + ";\n"
    )


def diff_report(existing: str, catalog) -> str:
    def tables_in(blob):
        m = re.search(r"window\.NC_SCHEMA_MAP = (\{.*\});", blob, re.DOTALL)
        if not m:
            return None
        try:
            return {t["name"]: t for t in json.loads(m.group(1)).get("tables", [])}
        except Exception:
            return None
    old = tables_in(existing)
    new = {t["name"]: t for t in catalog["tables"]}
    lines = ["schema-catalog.js is stale: the SQL in the repo no longer matches it.\n"]
    if old is None:
        return "".join(lines + ["  the committed map is missing or unreadable\n", "Run: python3 schema/build_database_map.py\n"])
    for name in sorted(set(new) - set(old)):
        lines.append(f"  + table {name} ({len(new[name]['columns'])} columns) is missing from the map\n")
    for name in sorted(set(old) - set(new)):
        lines.append(f"  - table {name} is in the map but no longer in the SQL\n")
    for name in sorted(set(old) & set(new)):
        added = [c["name"] for c in new[name]["columns"] if c["name"] not in {o["name"] for o in old[name]["columns"]}]
        removed = [c["name"] for c in old[name]["columns"] if c["name"] not in {o["name"] for o in new[name]["columns"]}]
        pols = len(new[name]["policies"]) - len(old[name]["policies"])
        if added or removed or pols:
            bits = []
            if added:
                bits.append("+columns " + ", ".join(added[:6]))
            if removed:
                bits.append("-columns " + ", ".join(removed[:6]))
            if pols:
                bits.append(f"{pols:+d} policies")
            lines.append(f"  ~ {name}: " + "; ".join(bits) + "\n")
    if len(lines) == 1:
        lines.append("  only generated metadata differs (a comment or the build date)\n")
    lines.append("Run: python3 schema/build_database_map.py\n")
    return "".join(lines)


def main(argv=None):
    parser = argparse.ArgumentParser(description="Build the dashboard database map from the tracked SQL.")
    parser.add_argument("--check", action="store_true", help="exit 1 when the committed map is stale")
    parser.add_argument("--output", default=OUTPUT)
    parser.add_argument("--access-only", action="store_true",
                        help="write only the policy/permission half (schema-access.js)")
    parser.add_argument("--sql", action="append", default=[], help="extra .sql path, relative to the repo")
    args = parser.parse_args(argv)
    catalog = build(args.sql)
    text = render(catalog, args.access_only)
    out_path = args.output if os.path.isabs(args.output) else os.path.join(REPO, args.output)
    if args.check:
        existing = open(out_path, encoding="utf-8").read() if os.path.isfile(out_path) else ""
        if existing == text:
            return 0
        sys.stderr.write(diff_report(existing, catalog))
        return 1
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as handle:
        handle.write(text)
    stats = catalog["stats"]
    print(f"wrote {args.output}: {stats['tables']} tables / {stats['columns']} columns / "
          f"{stats['policies']} policies / {stats['views']} views / {stats['functions']} functions")
    return 0


if __name__ == "__main__":
    sys.exit(main())
