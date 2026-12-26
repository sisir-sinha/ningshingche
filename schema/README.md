# Database map (`#/schema`)

One page that answers, for every table in the project's Supabase database:

- **which fields exist** — name, type, nullability, default, `CHECK` vocabulary,
  the column comment from the migration, and which migration added it;
- **how a row stops being visible** — a timestamp column (`deleted_at`), a status
  value (`comments.status = 'Unpublish'`), or a real `DELETE`;
- **who may touch it** — every RLS policy, the roles it grants, and the
  `dashboard_valid_permissions()` key that unlocks it;
- **which screen owns it** — the dashboard view and the app file that name the table,
  and the 23 tables that no dashboard screen has yet (blocks, appeals, roles,
  sessions, deletion requests, announcements, views/activity);
- **the rows themselves** — a filter/sort/page grid with inline editing, insert,
  hide and delete, where the map says the policies allow it.

## Two sources, deliberately apart

| Layer | File | Built by |
|---|---|---|
| Architecture (static) | `backend/assets/js/schema-catalog.js` | `python3 schema/build_database_map.py` |
| Evidence (live) | fetched per table when **Check database** is pressed | `backend/assets/js/schema.js` |

The dashboard is a static GitHub Pages site holding a publishable key, so it
cannot query `information_schema` — PostgREST only serves tables. That is why the
field list is compiled from the SQL in the repo rather than read from the
server. The runtime probe then asks each table for one row, which reveals:

- a table the database does not have (`missing`);
- a table this role's permissions refuse to open (`denied`);
- fields the live table answers with that the migrations never declared, and
  fields the migrations declare that the live table no longer returns (`drift`).

`schema/build_database_map.py` reads the DDL *and* the dynamic blocks: most of
the project's RLS is created by `do $$ … execute format('create policy %I on
public.%I …') $$` loops in migrations 004, 008, 014 and 031. The script expands
those loops the way `format()` would, applies every `drop policy if exists` in
file order, and so ends up with the policy set the database would actually have.
Without that, the page could not say that `content_reports` is readable and
triageable by the `forum` permission and never insertable or deletable.

## Keeping it honest

- The Pages workflow runs `python3 schema/build_database_map.py --check`, so a
  migration that lands without a rebuild fails the deploy instead of silently
  showing an older database. The output is deterministic (no build date; a
  `revision` hash of the SQL inputs is published instead).
- `backend/tests/schema-map.test.cjs` asserts the map covers every
  `create table`, that its access claims match the migrations, and — in jsdom —
  that the page renders fields, hides Save where RLS forbids writes, sends one
  `PATCH` per edit, distinguishes missing/denied/drift, and drafts SQL that names
  the rebuild step.
- The same map is copied into `NingshingChe-Web/public/dashboard/` because that
  repository deploys `ningshingche.com`; its workflow runs
  `scripts/check-schema-catalog.mjs` on the copy.

## What this page does not do

It cannot run `ALTER TABLE`, `GRANT` or `CREATE POLICY` — a browser with a
publishable key has no business issuing DDL, and the RLS policies would refuse
anyway. The **Draft a change** tab therefore generates the migration text
(`alter table … add column …`, the `comment on column`, and a reminder when the
table is RPC-only or the field will be unreachable), stores the draft locally so
the worklist survives a reload, and exports the set as one file. You run it, then
rebuild the map.

Row edits are real: one `PATCH` filtered by the primary key the map declares
(`lang` for `app_language_files`, not `id`), and only for columns the map does not
mark as protected (identity, generated, trigger-owned).

## Editing

| File | Role |
|---|---|
| `schema/build_database_map.py` | the compiler: SQL in, JSON asset out |
| `backend/assets/js/schema-catalog.js` | generated; never hand-edit |
| `backend/assets/js/schema-access.js` | the same map without field lists — `python3 schema/build_database_map.py --access-only --output backend/assets/js/schema-access.js` |
| `backend/assets/js/schema.js` | the page: list, fields, relations, access, rows, drafts |
| `backend/assets/css/styles.css` | the `.schema-*` block at the end of the file |
| `backend/tests/schema-map.test.cjs` | the guards above |
