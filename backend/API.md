# Editorial login API

The login page uses the existing Supabase RPC; it does not expose the removed CMS
CRUD, routing, or view APIs.

## `dashboard_login`

```text
POST https://slcpvmpsynkqdozvlsii.supabase.co/rest/v1/rpc/dashboard_login
Content-Type: application/json
apikey: <publishable browser key>
Authorization: Bearer <publishable browser key>
```

Request body:

```json
{
  "p_username": "editor",
  "p_password": "password",
  "p_remember": true,
  "p_user_agent": "browser user agent"
}
```

A successful result contains `ok`, `token`, `expires_at`, and `user`. The client
keeps the resulting session through the existing `NC.auth` session handling and
sends it with subsequent authenticated requests. Password verification and
session validation remain server-side.

## Client modules

- `NC.auth.login(username, password, remember)` starts authentication.
- `NC.api.rpc(name, payload)` calls a Supabase RPC with the configured request
  headers and timeout handling.
- `NC.utils.uuid()` and `NC.utils.setButtonLoading(...)` support login only.

See [`README.md`](./README.md) for the file layout and validation commands.
