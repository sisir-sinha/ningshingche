-- 065_device_tokens.sql
-- One row per installed app copy that asked to receive pushes: the FCM
-- registration token belonging to a signed-in reader. The push edge
-- function (push-notify) reads these with the service role; a reader can
-- only ever see or change their own rows.

create table if not exists public.device_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  token text not null unique,
  platform text not null default 'android',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists device_tokens_user_idx
  on public.device_tokens (user_id);

alter table public.device_tokens enable row level security;

drop policy if exists "a reader sees their own device tokens" on public.device_tokens;
create policy "a reader sees their own device tokens"
  on public.device_tokens for select
  to authenticated
  using (user_id = auth.uid());

drop policy if exists "a reader registers their own device tokens" on public.device_tokens;
create policy "a reader registers their own device tokens"
  on public.device_tokens for insert
  to authenticated
  with check (user_id = auth.uid());

drop policy if exists "a reader refreshes their own device tokens" on public.device_tokens;
create policy "a reader refreshes their own device tokens"
  on public.device_tokens for update
  to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

drop policy if exists "a reader removes their own device tokens" on public.device_tokens;
create policy "a reader removes their own device tokens"
  on public.device_tokens for delete
  to authenticated
  using (user_id = auth.uid());

grant select, insert, update, delete on public.device_tokens to authenticated;
