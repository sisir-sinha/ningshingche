-- STAGED: deploy only after backup, permission review and testing on staging.
-- Dashboard-controlled modal shown once a day when the app starts
-- (festival greetings such as New Year/Puja, notice-board announcements).
-- The app reads only active rows inside their starts_at/ends_at window,
-- highest priority first. Dashboard UI and its permission seed arrive in a
-- later change; writes here already require the 'announcements' dashboard
-- permission, so nothing can be published until that control exists.
-- When `html` is set, the app renders it exactly as pushed (HTML/CSS/JS in
-- a scrollable WebView, in the language it was pushed in, never translated);
-- title/body/image are the plain fallback for a quick text-only announcement.
begin;

create table public.app_announcements (
  id uuid primary key default gen_random_uuid(),
  kind text not null default 'greeting'
    check (kind in ('festival', 'notice', 'greeting', 'custom')),
  title text not null check (char_length(btrim(title)) between 1 and 150),
  body text not null default '' check (char_length(body) <= 2000),
  html text not null default '' check (char_length(html) <= 200000),
  image_url text not null default '' check (char_length(image_url) <= 2048),
  video_url text not null default '' check (char_length(video_url) <= 2048),
  action_label text not null default '' check (char_length(action_label) <= 60),
  action_url text not null default '' check (char_length(action_url) <= 2048),
  is_active boolean not null default true,
  priority integer not null default 0,
  starts_at timestamptz,
  ends_at timestamptz,
  created_by uuid,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  check (ends_at is null or starts_at is null or ends_at >= starts_at)
);

create index app_announcements_priority_created
  on public.app_announcements(priority desc, created_at desc)
  where is_active;

alter table public.app_announcements enable row level security;
revoke all on public.app_announcements from public, anon, authenticated;

-- Editing an announcement bumps updated_at, which the app keys its
-- "shown today" marker on: an edited announcement is shown again.
create or replace function public.app_announcements_touch_updated_at()
returns trigger
language plpgsql
set search_path = pg_catalog, public
as $$
begin
  new.updated_at = now();
  return new;
end $$;

drop trigger if exists app_announcements_touch_updated_at on public.app_announcements;
create trigger app_announcements_touch_updated_at
  before update on public.app_announcements
  for each row execute function public.app_announcements_touch_updated_at();

-- The app (including signed-out readers) may read only live announcements.
grant select on public.app_announcements to anon, authenticated;

create policy app_announcements_public_read
  on public.app_announcements
  for select
  to anon, authenticated
  using (
    is_active
    and (starts_at is null or starts_at <= now())
    and (ends_at is null or ends_at >= now())
  );

-- Publishing/editing is a dashboard act, gated like the other modules.
grant insert, update, delete on public.app_announcements to authenticated;

create policy app_announcements_dashboard_write
  on public.app_announcements
  for all
  to authenticated
  using (public.dashboard_has_permission('announcements'))
  with check (public.dashboard_has_permission('announcements'));

notify pgrst, 'reload schema';

commit;

-- Example only (fill in and uncomment after deploying, or use the dashboard).
-- `html` is rendered exactly as pushed — same markup, style and script, in
-- the language it was pushed in; the app never translates it.
-- insert into public.app_announcements (kind, title, html, is_active, starts_at, ends_at)
-- values (
--   'festival',
--   'শুভ নববর্ষ!',
--   '<div style="font-family:sans-serif;text-align:center;padding:24px">
--     <h1>শুভ নববর্ষ!</h1>
--     <p>নিংশিং চে পরিবারের পক্ষ থেকে সবাইকে নববর্ষের আন্তরিক শুভেচ্ছা।</p>
--   </div>',
--   true,
--   now(),
--   now() + interval '1 day'
-- );
--
-- If this migration was deployed before the `html` column existed, run:
-- alter table public.app_announcements
--   add column if not exists html text not null default ''
--   check (char_length(html) <= 200000),
--   add column if not exists video_url text not null default ''
--   check (char_length(video_url) <= 2048);
