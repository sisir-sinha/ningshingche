-- STAGING FIRST. Local-only consent deliberately removes server enforcement.
-- It does not prove that a user agreed; API clients can bypass the app dialog.
-- Preserve auth, author binding, profile, moderation and pending-review guards.
-- All 041-052 prerequisites must be applied first; unexpected definitions abort.
-- Existing acceptance records are not deleted by this migration.
begin;
do $$ begin
  if not exists (select 1 from pg_proc where oid=to_regprocedure('public.guard_reader_ugc_insert()') and prosecdef and md5(prosrc) in ('c4f3dd460079c6c2419759bd40eea3ff','dcc82db161c5e8596a2020ad92593607')) then
    raise exception 'Unexpected or missing public.guard_reader_ugc_insert(); review this migration before deployment';
  end if;
  if not exists (select 1 from pg_proc where oid=to_regprocedure('public.guard_reader_forum_content_edit()') and prosecdef and md5(prosrc) in ('f0798326b778e824df69cb2807b801ba','c75d9d8f9983152fbff35c9fcc936dc9')) then
    raise exception 'Unexpected or missing public.guard_reader_forum_content_edit(); review this migration before deployment';
  end if;
  if not exists (select 1 from pg_proc where oid=to_regprocedure('public.submit_reader_article(uuid,text,text,text,text)') and prosecdef and md5(prosrc) in ('a32c756fee073dfb0b57203d69e86ec5','2ea4571cb5e0fd69795221d1040e24eb')) then
    raise exception 'Unexpected or missing public.submit_reader_article(uuid,text,text,text,text); review this migration before deployment';
  end if;
  if not exists (select 1 from pg_proc where oid=to_regprocedure('public.reader_book_submission_ready()') and prosecdef and md5(prosrc) in ('9cb46026db38f95662a7cf7d66568182','05dc6d680ab73f13a37f470f11cb939e')) then
    raise exception 'Unexpected or missing public.reader_book_submission_ready(); review this migration before deployment';
  end if;
  if not exists (select 1 from pg_proc where oid=to_regprocedure('public.submit_reader_book(uuid,text,text,text,text,date,integer,numeric,text,text)') and prosecdef and md5(prosrc) in ('082ac011eb52d8a0e14fcacd3a850c81','706a5b5213eaf3bd2c847256cbca7149')) then
    raise exception 'Unexpected or missing public.submit_reader_book(uuid,text,text,text,text,date,integer,numeric,text,text); review this migration before deployment';
  end if;
end $$;

create or replace function public.guard_reader_ugc_insert()
returns trigger language plpgsql security definer set search_path = pg_catalog, public
as $$ declare me uuid := auth.uid(); area text; permission text;
begin
  area := case tg_table_name when 'comments' then 'comments' when 'forum_discussions' then 'forum' when 'forum_replies' then 'forum' else 'publishing' end;
  permission := case tg_table_name when 'comments' then 'comments' when 'forum_discussions' then 'forum' when 'forum_replies' then 'forum' when 'submitted_blogs' then 'submissions' else 'music' end;
  if public.dashboard_current_user_id() is not null and coalesce(public.dashboard_has_permission(permission),false) then return new; end if;
  if me is null then
    if tg_table_name='comments' and new.user_id is null then return new; end if;
    raise exception 'Sign in required' using errcode='42501';
  end if;
  if new.user_id is null then new.user_id := me;
  elsif new.user_id is distinct from me then raise exception 'Invalid author' using errcode='42501'; end if;
  if public.moderation_restricted(me,area) then raise exception 'Posting is temporarily restricted' using errcode='42501'; end if;
  return new;
end $$;

create or replace function public.guard_reader_forum_content_edit()
returns trigger language plpgsql security definer set search_path=pg_catalog,public
as $$ declare me uuid:=auth.uid(); changed boolean;
begin
  changed := (to_jsonb(new)->'body') is distinct from (to_jsonb(old)->'body');
  if tg_table_name='forum_discussions' then
    changed := changed or (to_jsonb(new)->'title') is distinct from (to_jsonb(old)->'title')
      or (to_jsonb(new)->'cover_image_url') is distinct from (to_jsonb(old)->'cover_image_url');
  end if;
  if not changed then return new; end if;
  if public.dashboard_current_user_id() is not null and coalesce(public.dashboard_has_permission('forum'),false) then return new; end if;
  -- No-JWT maintenance is left to existing database privileges/RLS; this is not
  -- a replacement for auditing SECURITY DEFINER functions or privileged writes.
  if me is null then return new; end if;
  if old.user_id is distinct from me or new.user_id is distinct from me then
    raise exception 'Invalid author' using errcode='42501'; end if;
  if public.moderation_restricted(me,'forum') then
    raise exception 'Posting is temporarily restricted' using errcode='42501'; end if;
  return new;
end $$;

create or replace function public.submit_reader_article(
    p_id uuid,
    p_title text,
    p_content text,
    p_thumbnail text default '',
    p_imgbb_delete_url text default ''
)
returns setof public.submitted_blogs
language plpgsql
security definer
set search_path = pg_catalog, public
as $$
declare
    me uuid := auth.uid();
    profile_row public.profiles;
    clean_title text := btrim(coalesce(p_title, ''));
    clean_content text := btrim(coalesce(p_content, ''));
    clean_plain text;
begin
    if me is null then
        raise exception 'A valid sign-in is required to submit an article.'
            using errcode = '42501';
    end if;

    if p_id is null then
        raise exception 'A request id is required.' using errcode = '22023';
    end if;

    clean_plain := btrim(regexp_replace(clean_content, '<[^>]*>', ' ', 'g'));
    if length(clean_title) not between 1 and 250 then
        raise exception 'Article title must contain 1 to 250 characters.'
            using errcode = '22023';
    end if;
    if length(clean_plain) < 1 or length(clean_content) > 200000 then
        raise exception 'Article content is empty or too long.'
            using errcode = '22023';
    end if;
    if length(coalesce(p_thumbnail, '')) > 2048
       or length(coalesce(p_imgbb_delete_url, '')) > 2048 then
        raise exception 'An image URL is too long.' using errcode = '22023';
    end if;

    select p.* into profile_row
      from public.profiles p
     where p.id = me;

    if profile_row.id is null then
        raise exception 'Complete your profile before submitting an article.'
            using errcode = '42501', hint = 'profile_required';
    end if;

    if btrim(coalesce(profile_row.first_name, '')) = ''
       or btrim(coalesce(profile_row.last_name, '')) = ''
       or btrim(coalesce(profile_row.avatar_url, '')) = ''
       or btrim(coalesce(profile_row.about, '')) = ''
       or btrim(coalesce(profile_row.phone, '')) = ''
       or btrim(coalesce(profile_row.address, '')) = ''
       or btrim(coalesce(profile_row.designation, '')) = '' then
        raise exception 'Complete your profile before submitting an article.'
            using errcode = '42501', hint = 'profile_required';
    end if;

    insert into public.submitted_blogs (
        id, title, designation, address, phone, thumbnail, imgbb_delete_url,
        writer_name, writer_designation, writer_profile_image, writer_email,
        writer_facebook, content_title, content, status, converted_blog_id, user_id
    ) values (
        p_id,
        clean_title,
        coalesce(profile_row.designation, ''),
        coalesce(profile_row.address, ''),
        coalesce(profile_row.phone, ''),
        btrim(coalesce(p_thumbnail, '')),
        btrim(coalesce(p_imgbb_delete_url, '')),
        coalesce(
            nullif(btrim(concat_ws(' ', profile_row.first_name, profile_row.last_name)), ''),
            nullif(btrim(profile_row.name), ''),
            'Reader'
        ),
        coalesce(profile_row.designation, ''),
        coalesce(profile_row.avatar_url, ''),
        coalesce(nullif(btrim(profile_row.email), ''), auth.jwt() ->> 'email', ''),
        coalesce(profile_row.facebook_id, ''),
        clean_title,
        clean_content,
        'Pending',
        null,
        me
    )
    on conflict (id) do nothing;

    return query
        select s.*
          from public.submitted_blogs s
         where s.id = p_id
           and s.user_id = me;

    if not found then
        raise exception 'That submission id is already in use.' using errcode = '23505';
    end if;
end;
$$;

create or replace function public.reader_book_submission_ready() returns boolean
language plpgsql stable security definer set search_path=pg_catalog,public as $$
declare me uuid := auth.uid(); p public.profiles;
begin
  if me is null then raise exception 'Sign in required' using errcode='42501'; end if;
  if public.moderation_restricted(me,'publishing') then
    raise exception 'Publishing is restricted' using errcode='42501'; end if;
  select * into p from public.profiles where id=me;
  if p.id is null or btrim(coalesce(p.first_name,''))='' or btrim(coalesce(p.last_name,''))='' or
     btrim(coalesce(p.avatar_url,''))='' or btrim(coalesce(p.about,''))='' or
     btrim(coalesce(p.phone,''))='' or btrim(coalesce(p.address,''))='' or
     btrim(coalesce(p.designation,''))='' then
    raise exception 'Complete your profile' using errcode='42501',hint='profile_required'; end if;
  return true;
end $$;

create or replace function public.submit_reader_book(p_id uuid, p_title text, p_author text, p_edition text,
  p_category text, p_date date, p_pages integer, p_size_mb numeric, p_description text, p_link text)
returns uuid language plpgsql security definer set search_path=pg_catalog,public as $$
declare me uuid := auth.uid(); profile_row public.profiles; existing public.reader_book_submissions;
begin
  if me is null then raise exception 'Sign in required' using errcode='42501'; end if;
  if public.moderation_restricted(me,'publishing') then
    raise exception 'Publishing is restricted' using errcode='42501'; end if;
  select * into profile_row from public.profiles where id=me;
  if profile_row.id is null or btrim(coalesce(profile_row.first_name,''))='' or
     btrim(coalesce(profile_row.last_name,''))='' or btrim(coalesce(profile_row.avatar_url,''))='' or
     btrim(coalesce(profile_row.about,''))='' or btrim(coalesce(profile_row.phone,''))='' or
     btrim(coalesce(profile_row.address,''))='' or btrim(coalesce(profile_row.designation,''))='' then
    raise exception 'Complete your profile' using errcode='42501',hint='profile_required'; end if;
  if p_id is null or length(btrim(coalesce(p_title,''))) not between 1 and 250 or
     length(coalesce(p_author,''))>250 or length(coalesce(p_edition,''))>200 or
     length(coalesce(p_category,''))>200 or length(coalesce(p_description,''))>10000 or
     coalesce(p_pages,0) not between 0 and 1000000 or coalesce(p_size_mb,0) not between 0 and 999999 or
     length(coalesce(p_link,''))>2048 or
     coalesce(p_link,'') !~ '^https://(upload[.]satoru[.]click/files/|i[.]ibb[.]co/)[A-Za-z0-9_./-]+$' then
    raise exception 'Invalid book details' using errcode='22023'; end if;
  insert into public.reader_book_submissions(id,user_id,title,author_or_editor,edition,category,
    book_published_date,page_count,file_size_mb,description,link)
  values(p_id,me,btrim(p_title),btrim(coalesce(p_author,'')),btrim(coalesce(p_edition,'')),
    btrim(coalesce(p_category,'')),p_date,coalesce(p_pages,0),coalesce(p_size_mb,0),
    btrim(coalesce(p_description,'')),p_link) on conflict(id) do nothing;
  select * into existing from public.reader_book_submissions where id=p_id;
  if existing.user_id is distinct from me or existing.title is distinct from btrim(p_title) or
     existing.link is distinct from p_link or existing.author_or_editor is distinct from btrim(coalesce(p_author,'')) or
     existing.edition is distinct from btrim(coalesce(p_edition,'')) or existing.category is distinct from btrim(coalesce(p_category,'')) or
     existing.book_published_date is distinct from p_date or existing.page_count is distinct from coalesce(p_pages,0) or
     existing.file_size_mb is distinct from coalesce(p_size_mb,0) or existing.description is distinct from btrim(coalesce(p_description,'')) then
    raise exception 'Submission id already in use' using errcode='23505'; end if;
  return p_id;
end $$;

notify pgrst, 'reload schema';
commit;
