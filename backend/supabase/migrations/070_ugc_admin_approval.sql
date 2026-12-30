-- Reader-uploaded songs need editorial approval. Article comments are the
-- deliberate exception: a signed-in reader's new comment is published immediately.
--
-- Existing rows are not moderation-queued by this migration. In particular, the
-- one existing Unpublish article comment remains hidden for staff review. The
-- comment trigger below is INSERT-only; it does not backfill or rewrite old rows.
begin;

do $approval_prerequisites$
begin
  if to_regclass('public.music_tracks') is null
     or to_regclass('public.comments') is null then
    raise exception 'UGC approval requires the music_tracks and comments tables';
  end if;
  if to_regprocedure('public.dashboard_has_permission(text)') is null
     or to_regprocedure('public.dashboard_current_user_id()') is null then
    raise exception 'UGC approval requires the dashboard permission helpers';
  end if;
end
$approval_prerequisites$;

-- ---------------------------------------------------------------------------
-- Songs: Published is the public state; Pending and Rejected are private to
-- the owner's workspace and the Music dashboard. The default keeps staff-added
-- catalogue tracks and JSON imports working without a client status field.
-- ---------------------------------------------------------------------------
alter table public.music_tracks
  add column if not exists status text not null default 'Published';
alter table public.music_tracks alter column status set default 'Published';
update public.music_tracks set status = 'Published' where status is null;
alter table public.music_tracks alter column status set not null;

do $music_status$
begin
  if not exists (
    select 1 from pg_constraint
    where conname = 'music_tracks_approval_status_check'
      and conrelid = 'public.music_tracks'::regclass
  ) then
    alter table public.music_tracks
      add constraint music_tracks_approval_status_check
      check (status in ('Pending', 'Published', 'Rejected'));
  end if;
end
$music_status$;

create index if not exists music_tracks_status_created_idx
  on public.music_tracks (status, created_at desc);

-- Do not let an API role add a later trigger or truncate past row security.
-- Dashboard CRUD uses the existing SELECT/INSERT/UPDATE/DELETE grants.
revoke truncate, trigger, references on table public.music_tracks
  from anon, authenticated;
revoke truncate, trigger, references on table public.comments
  from anon, authenticated;

-- A reader can never choose Published/Rejected, and cannot approve their own
-- pending row later. SQL maintenance and service-role connections have no
-- reader JWT and retain their normal administrative behaviour.
create or replace function public.music_tracks_approval_guard()
returns trigger
language plpgsql
security invoker
set search_path = pg_catalog, public
as $guard$
declare
  staff boolean := coalesce(public.dashboard_has_permission('music'), false);
begin
  if auth.uid() is not null and not staff then
    if tg_op = 'INSERT' then
      new.status := 'Pending';
    elsif new.status is distinct from old.status then
      raise exception 'Only music moderators can change song status'
        using errcode = '42501';
    end if;
  end if;
  return new;
end;
$guard$;

revoke all on function public.music_tracks_approval_guard() from public, anon, authenticated;
drop trigger if exists music_tracks_approval_guard on public.music_tracks;
create trigger music_tracks_approval_guard
  before insert or update on public.music_tracks
  for each row execute function public.music_tracks_approval_guard();

-- Public table reads expose published songs only. The owner's pending history
-- has its own RPC below, so an authenticated reader cannot accidentally see
-- their Draft/Pending rows through the public catalogue endpoint.
drop policy if exists music_tracks_public_read on public.music_tracks;
create policy music_tracks_public_read on public.music_tracks
  for select to anon, authenticated
  using (status = 'Published');

drop policy if exists music_tracks_authenticated_insert on public.music_tracks;
create policy music_tracks_authenticated_insert on public.music_tracks
  for insert to authenticated
  with check (
    auth.uid() is not null
    and (user_id is null or user_id = auth.uid())
    and status = 'Pending'
  );

-- Owner-only history for Android. SECURITY DEFINER is necessary because the
-- public SELECT policy intentionally does not include a reader's pending rows.
create or replace function public.my_music_tracks()
returns setof public.music_tracks
language plpgsql
stable
security definer
set search_path = pg_catalog, public
as $function$
begin
  if auth.uid() is null then
    raise exception 'Sign in required' using errcode = '42501';
  end if;
  return query
    select t.* from public.music_tracks t
    where t.user_id = auth.uid()
    order by t.created_at desc, t.id desc;
end;
$function$;

revoke all on function public.my_music_tracks() from public, anon;
grant execute on function public.my_music_tracks() to authenticated;

-- The Music dashboard can review the same Pending queue as the Books dashboard.
create or replace function public.dashboard_music_submissions()
returns setof public.music_tracks
language plpgsql
stable
security definer
set search_path = pg_catalog, public
as $function$
begin
  if public.dashboard_current_user_id() is null
     or not coalesce(public.dashboard_has_permission('music'), false) then
    raise exception 'Music permission required' using errcode = '42501';
  end if;
  return query
    select t.* from public.music_tracks t
    where t.status = 'Pending'
    order by t.created_at asc, t.id asc
    limit 500;
end;
$function$;

create or replace function public.dashboard_review_music(p_id uuid, p_action text)
returns uuid
language plpgsql
security definer
set search_path = pg_catalog, public
as $function$
declare
  actor uuid := public.dashboard_current_user_id();
  item public.music_tracks;
  action text := lower(btrim(coalesce(p_action, '')));
begin
  if actor is null or not coalesce(public.dashboard_has_permission('music'), false) then
    raise exception 'Music permission required' using errcode = '42501';
  end if;
  if action not in ('approve', 'reject') then
    raise exception 'Invalid action' using errcode = '22023';
  end if;
  select * into item from public.music_tracks t where t.id = p_id for update;
  if item.id is null then
    raise exception 'Submission not found' using errcode = '22023';
  end if;
  if item.user_id = actor then
    raise exception 'Cannot review your own submission' using errcode = '42501';
  end if;
  if item.status <> 'Pending' then
    raise exception 'Already reviewed' using errcode = '22023';
  end if;
  update public.music_tracks t
    set status = case when action = 'approve' then 'Published' else 'Rejected' end
    where t.id = p_id;
  return p_id;
end;
$function$;

revoke all on function public.dashboard_music_submissions() from public;
revoke all on function public.dashboard_review_music(uuid, text) from public;
grant execute on function public.dashboard_music_submissions() to anon, authenticated;
grant execute on function public.dashboard_review_music(uuid, text) to anon, authenticated;

-- ---------------------------------------------------------------------------
-- Article comments: no approval queue. The insert trigger makes the server-side
-- rule true even for an older client that still sends Unpublish. Staff retain
-- their dashboard moderation policies and existing rows are not changed.
-- ---------------------------------------------------------------------------
create or replace function public.article_comment_publication_guard()
returns trigger
language plpgsql
security invoker
set search_path = pg_catalog, public
as $guard$
declare
  staff boolean := coalesce(public.dashboard_has_permission('comments'), false);
begin
  if tg_op = 'INSERT' and auth.uid() is not null and not staff then
    new.status := 'Publish';
  end if;
  return new;
end;
$guard$;

revoke all on function public.article_comment_publication_guard() from public, anon, authenticated;
drop trigger if exists article_comment_publication_guard on public.comments;
create trigger article_comment_publication_guard
  before insert on public.comments
  for each row execute function public.article_comment_publication_guard();

-- Remove the legacy Unpublish-only permissive policy. Permissive policies are
-- ORed, so leaving it in place would make the new Publish path impossible.
drop policy if exists comments_registered_insert on public.comments;
drop policy if exists comments_public_insert on public.comments;
create policy comments_public_insert on public.comments
  for insert to authenticated
  with check (
    auth.uid() is not null
    and coalesce(auth.jwt() ->> 'is_anonymous', 'false') <> 'true'
    and user_id = auth.uid()
    and status = 'Publish'
  );

drop policy if exists comments_require_reader_login on public.comments;
create policy comments_require_reader_login on public.comments
  as restrictive for insert to anon, authenticated
  with check (
    (
      auth.uid() is not null
      and coalesce(auth.jwt() ->> 'is_anonymous', 'false') <> 'true'
      and user_id = auth.uid()
      and status = 'Publish'
    )
    or coalesce(public.dashboard_has_permission('comments'), false)
  );

notify pgrst, 'reload schema';
commit;
