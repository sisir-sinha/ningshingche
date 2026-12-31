# Ningshing Che — editorial login

The editorial CMS dashboard, its views, and its hash router have been removed.
`backend/index.html` is now a login-only page. The reader Android app, public
website, reader routes, database records, and migrations are separate and are not
changed by this cleanup.

## Login files

- `index.html` — login screen only.
- `assets/css/login.css` — login styling.
- `assets/js/config.js` — browser-safe Supabase configuration and `NC` state.
- `assets/js/utils.js` — UUID and login-button helpers; no hash routing.
- `assets/js/auth.js` — server-backed session handling.
- `assets/js/api.js` — request/RPC helpers used by authentication.
- `assets/js/login.js` — login form behavior.

Authentication follows `NC.auth.login` → `NC.api.rpc('dashboard_login', ...)`.
The database validates the username and password; no demo credential is shipped
in the page or configuration.

## Database validation

SQL migrations are retained. The generated schema maps under `../schema/generated/`
are developer validation artifacts, not files loaded by the login page. See
[`../schema/README.md`](../schema/README.md) for rebuild and check commands.

## Tests

`backend/tests/dashboard-login.test.cjs` checks the login-only entry and runs the
authentication chain with mocked network and storage. Other app, reader, and SQL
tests remain independent of the removed CMS views.
