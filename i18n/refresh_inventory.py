#!/usr/bin/env python3
"""Builds the Bishnupriya-translation inventory from the Kotlin sources.

Scans `app/src/main/java` for Bengali string literals, drops anything that is
not user-visible (keys, ids, log lines, SQL, code fragments), de-duplicates and
writes one row per distinct string with its occurrence count and the screens it
appears in.

`kind` decides whether a string reaches the dashboard's Languages page: `ui`
rows do, `content` rows (publication text from the files in `CONTENT_FILES`)
do not. The content label is applied only when every file mentioning the string
is a content file, so a section name that the drawer also shows stays
translatable. The `bishnupriya` column is what a reviewer fills in; nothing in the
app is translated until that column has a value.

Usage (from the repository root):
    python3 i18n/refresh_inventory.py            # rewrite i18n/strings_inventory.csv
    python3 i18n/refresh_inventory.py --check    # fail if the file is stale
"""
from __future__ import annotations

import csv
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/java"
OUT = ROOT / "i18n/strings_inventory.csv"

# Files that carry publication content rather than interface chrome. Their text
# is what the magazine publishes (author bios, standing copy), so it is listed
# for completeness but is not part of the UI translation.
CONTENT_FILES = frozenset({
    "NinghsingCheContentData.kt",
    "WordLogic.kt",
    "ManipuriQuiz.kt",
    "LibrarySections.kt",  # Publication-title matching, not interface copy.
    "AuthorProfiles.kt",
    "SiteContact.kt",
})

BENGALI = re.compile(r"[\u0980-\u09FF]")
LITERAL = re.compile(r'"((?:[^"\\\n]|\\.)*)"')
INTERPOLATION = re.compile(r"\$\{[^}]*\}|\$[A-Za-z_][A-Za-z0-9_]*")

# Strings that are technically Bengali but are not UI copy.
NOISE = re.compile(
    r"^(?:[a-z0-9_/.-]+|https?://\S+|\+?\d[\d\s()-]*)$", re.IGNORECASE
)


def looks_like_pattern(value: str) -> bool:
    """Regex source rather than copy: `(20\\d{2}|২০\\d{2})`, `^(?:নিংশিংচে|…)$`.

    These contain Bengali because the pattern matches Bengali text, but nobody
    reads them and translating one would break the match it is written for.
    """
    text = value.strip()
    return bool(re.search(r"\\[dDwWsS]|\(\?:", text)) or (text.startswith("^") and text.endswith("$"))


# Markdown structure at the start of a literal: a heading (`### …`), a list item
# (`- …`, `* …`, `• …`), a horizontal rule (`--- …`), bold (`**…`), or an italic
# wrapper (`*গান*`). The owner asked for the Bengali wording on the page, not the
# markup these strings are built with.
MARKDOWN_LEAD = re.compile(r"^\s*(?:#{1,6}\s|[-*•]\s|--+\s?|\*\S|\d+\.\s)")


def is_prompt_block(value: str, filename: str) -> bool:
    """Markdown scaffolding rather than a label on a screen.

    `### সম্পর্কিত জিজ্ঞাসা:` is appended to the AI context and stripped back out
    of the answer; `• **বিভাগ:** {1}` is a bulleted block heading the model
    reads. Translating one changes a prompt, and the bullets and hashes are noise
    in a translation sheet whoever reads it.
    """
    if MARKDOWN_LEAD.match(value):
        return True
    return filename == "NinghsingCheAiAssistant.kt" and bool(re.match(r"^\s*(?:-\s*)?\*{2}", value))


def is_ui_copy(value: str, filename: str = "") -> bool:
    if not BENGALI.search(value):
        return False
    if NOISE.match(value.strip()):
        return False
    if looks_like_pattern(value) or is_prompt_block(value, filename):
        return False
    # GraphQL/SQL/JSON fragments and path-ish strings are never shown verbatim.
    # `&` is not on this list: it was there for query strings, but a heading like
    # `পঠন সেটিংস (Font & Spacing)` is read by a person, and an ampersand is not
    # a way to tell copy from a query.
    lowered = value.lower()
    if any(token in lowered for token in ("select ", "insert into", "json", "eq.")):
        return False
    return True


def normalise(value: str) -> tuple[str, str]:
    """Rewrites interpolations as numbered slots.

    `গান ${count}টি` and `গান ${total}টি` are one string to a translator, and it
    becomes `গান {1}টি` — the same form `t()` fills at runtime, so the CSV key is
    exactly what the call site passes.
    """
    counter = {"n": 0}

    def slot(_match):
        counter["n"] += 1
        return "{" + str(counter["n"]) + "}"

    return INTERPOLATION.sub(slot, value).strip(), counter["n"]


def collect():
    entries: dict[str, dict] = defaultdict(
        lambda: {"count": 0, "files": set(), "kind": "ui", "slots": 0}
    )
    for path in sorted(SRC.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        for raw in LITERAL.findall(text):
            value = raw.replace('\\"', '"').replace("\\n", " ").replace('\\$', '$')
            if not is_ui_copy(value, path.name):
                continue
            key, slots = normalise(value)
            if not key:
                continue
            bucket = entries[key]
            bucket["count"] += 1
            bucket["files"].add(path.name)
            bucket["slots"] = max(bucket["slots"], slots)
    # A string counts as publication content only when *every* file that mentions
    # it is a content file. A section name like `লেখক` or `বার্ষিক সংখ্যা` is
    # written in the drawer and the navigation as well as in the content data, and
    # the readers of those screens have to be able to translate it.
    for meta in entries.values():
        if meta["files"] <= CONTENT_FILES:
            meta["kind"] = "content"
    return entries


def write(entries) -> None:
    OUT.parent.mkdir(parents=True, exist_ok=True)
    rows = sorted(entries.items(), key=lambda kv: (-kv[1]["count"], kv[0]))
    with OUT.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.writer(handle)
        writer.writerow(["bengali", "bishnupriya", "kind", "uses", "slots", "screens"])
        for key, meta in rows:
            writer.writerow(
                [
                    key,
                    "",
                    meta["kind"],
                    meta["count"],
                    meta["slots"],
                    ", ".join(sorted(meta["files"])),
                ]
            )
    print(f"wrote {OUT.relative_to(ROOT)}: {len(rows)} distinct strings")


def main(argv) -> int:
    entries = collect()
    if "--check" in argv:
        if not OUT.exists():
            print("missing inventory")
            return 1
        before = OUT.read_text(encoding="utf-8")
        write(entries)
        after = OUT.read_text(encoding="utf-8")
        return 0 if before == after else 1
    write(entries)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
