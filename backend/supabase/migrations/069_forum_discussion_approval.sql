-- Reader-created forum discussions wait for a forum moderator.
--
-- This migration is additive and safe to run again. It deliberately leaves the
-- table's Publish default alone: the dashboard's direct-table inserts keep
-- their current behaviour, while every non-staff insert is forced to Draft.
-- The public views and RPCs continue to expose Publish rows only.
begin;

-- Supabase's default table privileges include more than the forum needs. In
-- particular, TRIGGER could let a client add a later trigger that changes NEW,
-- and TRUNCATE does not pass through row-level security or row triggers. The
-- dashboard still uses the existing DML grants; its writes remain guarded by
-- the forum RLS policies and this trigger.
revoke truncate, trigger, references on table public.forum_discussions
  from anon, authenticated;

create or replace function public.forum_discussions_approval_guard()
returns trigger
language plpgsql
security invoker
set search_path = pg_catalog, public
as $guard$
declare
  staff boolean := coalesce(public.dashboard_has_permission('forum'), false);
  -- A SECURITY DEFINER RPC changes current_user to its owner, but not
  -- session_user or the request settings. Do not mistake that owner for a
  -- maintenance connection. Service-role JWTs are the other privileged path.
  service_role boolean := coalesce(
    current_user = 'service_role'
    or current_setting('request.jwt.claim.role', true) = 'service_role'
    or coalesce(auth.jwt() ->> 'role', '') = 'service_role',
    false
  );
  maintenance boolean := coalesce(
    auth.uid() is null and (
      service_role or (
        session_user in ('postgres', 'supabase_admin')
        and current_user in ('postgres', 'supabase_admin')
        -- PostgREST supplies request settings even for a guest request. A SQL
        -- Editor/maintenance connection does not, so this exception cannot be
        -- reached by an ordinary API call through a definer function.
        and current_setting('request.headers', true) is null
        and current_setting('request.jwt.claims', true) is null
        and current_setting('request.jwt.claim.sub', true) is null
      )
    ),
    false
  );
begin
  if not staff and not maintenance then
    if tg_op = 'INSERT' then
      -- A client-supplied status is never an approval. This also covers a
      -- direct PostgREST insert and the SECURITY DEFINER creation RPC.
      new.status := 'Draft';
    elsif new.status is distinct from old.status then
      raise exception 'Only forum moderators can change discussion status'
        using errcode = '42501';
    end if;
  end if;
  return new;
end;
$guard$;

revoke all on function public.forum_discussions_approval_guard() from public, anon, authenticated;

drop trigger if exists forum_discussions_approval_guard on public.forum_discussions;
create trigger forum_discussions_approval_guard
  before insert or update on public.forum_discussions
  for each row execute function public.forum_discussions_approval_guard();

-- The old RPC returned forum_discussion(new_id), whose Publish-only view now
-- deliberately returns null for a Draft. Return the submitting reader's own
-- Draft projection instead; do not weaken forum_discussion or either public
-- view to make that response possible.
create or replace function public.forum_create_discussion(
  p_category_slug text,
  p_title text,
  p_body text,
  p_cover_image_url text default '',
  p_cover_delete_url text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $function$
declare
  category public.forum_categories%rowtype;
  profile public.profiles%rowtype;
  clean_title text := btrim(coalesce(p_title, ''));
  clean_body text := btrim(coalesce(p_body, ''));
  cover text := btrim(coalesce(p_cover_image_url, ''));
  cover_delete text := btrim(coalesce(p_cover_delete_url, ''));
  new_row public.forum_discussions%rowtype;
  row_data jsonb;
begin
  if auth.uid() is null then
    raise exception 'a new discussion needs a signed-in reader'
      using errcode = '42501';
  end if;

  select * into category
    from public.forum_categories k
   where k.slug = btrim(coalesce(p_category_slug, ''));

  if category.id is null then
    raise exception 'no such forum category' using errcode = '22023';
  end if;

  if category.is_locked then
    raise exception 'this forum category is closed' using errcode = '22023';
  end if;

  if public.forum_text_units(clean_title) < 4 or char_length(clean_title) > 160 then
    raise exception 'a discussion title is at least 4 characters (and at most 160)'
      using errcode = '22023';
  end if;

  -- Counted as text, not as markup: see `forum_plain_text`.
  if public.forum_text_units(public.forum_plain_text(clean_body)) < 1
     or char_length(public.forum_plain_text(clean_body)) > 8000 then
    raise exception 'a discussion body is at least 1 character (and at most 8000)'
      using errcode = '22023';
  end if;

  if cover <> '' and (char_length(cover) > 600 or cover !~* '^https?://') then
    raise exception 'a cover image is an http(s) url' using errcode = '22023';
  end if;

  select * into profile from public.profiles p where p.id = auth.uid();

  insert into public.forum_discussions
    (category_id, user_id, title, body, status, cover_image_url, cover_delete_url)
  values
    (category.id, auth.uid(), clean_title, clean_body, 'Draft', cover, cover_delete)
  returning * into new_row;

  row_data := jsonb_build_object(
    'id', new_row.id,
    'category_id', new_row.category_id,
    'category_slug', category.slug,
    'category_title', category.title,
    'title', new_row.title,
    'excerpt', left(regexp_replace(new_row.body, '<[^>]*>', ' ', 'g'), 240),
    'body', new_row.body,
    'author_id', new_row.user_id,
    'author_name', coalesce(
      nullif(btrim(new_row.author_name), ''),
      nullif(btrim(profile.name), ''),
      'নিংশিং চে পাঠক'
    ),
    'author_avatar_url', coalesce(profile.avatar_url, ''),
    'status', new_row.status,
    'views_count', new_row.views_count,
    'replies_count', new_row.replies_count,
    'created_at', new_row.created_at,
    'last_reply_at', new_row.last_reply_at,
    'updated_at', new_row.updated_at,
    'cover_image_url', new_row.cover_image_url,
    'is_official', new_row.is_official
  );

  return jsonb_build_object('discussion', row_data, 'replies', '[]'::jsonb);
end;
$function$;

revoke all on function public.forum_create_discussion(text, text, text, text, text)
  from public, anon, authenticated;
grant execute on function public.forum_create_discussion(text, text, text, text, text)
  to authenticated;

-- A reader's Draft does not notify anyone on insert. When a forum moderator
-- approves it, reuse the existing fan-out exactly once. Restoring an already
-- hidden thread keeps its previous behavior and does not send a second notice.
drop trigger if exists forum_notify_new_discussion_on_approval on public.forum_discussions;
create trigger forum_notify_new_discussion_on_approval
  after update of status on public.forum_discussions
  for each row
  when (old.status = 'Draft' and new.status = 'Publish')
  execute function public.forum_notify_new_discussion();

-- Keep the moderation vocabulary explicit. Existing rows are Publish rows; the
-- constraint does not rewrite them or any existing hidden discussion.
do $forum_status$
begin
  if not exists (
    select 1 from pg_constraint
    where conname = 'forum_discussions_approval_status_check'
      and conrelid = 'public.forum_discussions'::regclass
  ) then
    alter table public.forum_discussions
      add constraint forum_discussions_approval_status_check
      check (status in ('Draft', 'Publish', 'Unpublish'));
  end if;
end
$forum_status$;

notify pgrst, 'reload schema';
commit;
