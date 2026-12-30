-- Announcements become a real dashboard module (055 made the table and
-- the app modal; the control never arrived): the 'announcements'
-- permission key joins the allow-list so it can be granted in Users &
-- Roles, each row gains the two switches the dashboard form offers --
-- auto_popup (the app shows it on start, once a day as before) and
-- push_on_publish (going live sends an Android notification to every
-- signed-in install through push-notify, 066's pattern) -- and the
-- dashboard gets read/write policies like every other module (055's
-- write policy was authenticated-only, which the dashboard's anon-role
-- requests cannot use).
--
-- The push fires when an announcement goes live: created already
-- active inside its window, or flipped from inactive to active inside
-- its window. A future starts_at does not push at save time; publish
-- it when its moment comes. Push delivery itself still needs the
-- Firebase secrets (FCM_SERVICE_ACCOUNT_JSON + FCM_PROJECT_ID) and the
-- real google-services.json on the app side; until then push-notify
-- answers fcm_not_configured and sends nothing.
--
-- Additive and safe to run again.

begin;

create or replace function public.dashboard_valid_permissions()
returns text[]
language sql
immutable
set search_path = public, pg_temp
as $$
  select array[
    'dashboard', 'registered-users', 'authors', 'blogs', 'categories', 'comments',
    'forum', 'galleries', 'books', 'submissions', 'videos', 'music', 'analytics',
    'settings', 'access-control', 'games', 'announcements'
  ]::text[];
$$;

update public.dashboard_roles
   set menu_permissions = public.dashboard_valid_permissions()
 where slug = 'super-admin';

alter table public.app_announcements
  add column if not exists auto_popup boolean not null default true,
  add column if not exists push_on_publish boolean not null default true;

grant select, insert, update, delete
  on public.app_announcements
  to anon, authenticated;

drop policy if exists app_announcements_dashboard_read on public.app_announcements;
create policy app_announcements_dashboard_read
  on public.app_announcements for select to anon, authenticated
  using (public.dashboard_has_permission('announcements'));

drop policy if exists app_announcements_dashboard_write on public.app_announcements;
create policy app_announcements_dashboard_write
  on public.app_announcements for all to anon, authenticated
  using (public.dashboard_has_permission('announcements'))
  with check (public.dashboard_has_permission('announcements'));

create or replace function public.notify_announcement_push()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  secret text;
begin
  if not new.is_active or not new.push_on_publish then
    return new;
  end if;
  if tg_op = 'UPDATE' and old.is_active then
    return new;
  end if;
  if new.starts_at is not null and new.starts_at > timezone('utc', now()) then
    return new;
  end if;
  if new.ends_at is not null and new.ends_at <= timezone('utc', now()) then
    return new;
  end if;

  select decrypted_secret into secret
    from vault.decrypted_secrets
   where name = 'push_webhook_secret'
   limit 1;

  perform net.http_post(
    url := 'https://slcpvmpsynkqdozvlsii.supabase.co/functions/v1/push-notify',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'X-Webhook-Secret', coalesce(secret, '')
    ),
    body := jsonb_build_object(
      'type', 'ANNOUNCEMENT',
      'record', row_to_json(new)
    ),
    timeout_milliseconds := 10000
  );

  return new;
end;
$$;

drop trigger if exists app_announcements_push on public.app_announcements;
create trigger app_announcements_push
  after insert or update of is_active, starts_at, push_on_publish
  on public.app_announcements
  for each row execute function public.notify_announcement_push();

notify pgrst, 'reload schema';

commit;
