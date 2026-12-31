# Database schema validation

The editorial dashboard is now a login-only page. The generated files in
`schema/generated/` are developer validation artifacts, not dashboard screens or
published application assets.

## What is generated

- `schema/generated/schema-catalog.js` contains tables, columns, relationships,
  views, functions, policies, and access metadata derived from the tracked SQL.
- `schema/generated/schema-access.js` is the policy/permission-only variant.

The inputs are `backend/supabase/schema.sql` and every numbered file in
`backend/supabase/migrations/`. Database records and migrations are unchanged by
the login-only UI cleanup.

## Rebuild and check

```sh
python3 schema/build_database_map.py
python3 schema/build_database_map.py --check
```

To write only the access variant:

```sh
python3 schema/build_database_map.py \
  --access-only --output schema/generated/schema-access.js
```

The Pages workflow runs the check so a migration cannot silently leave the
validation metadata stale. `backend/tests/schema-map.test.cjs` also checks table
coverage and ensures the removed CMS router/screens do not reappear in the
catalog. The map is not loaded by `backend/index.html` or the login script.
