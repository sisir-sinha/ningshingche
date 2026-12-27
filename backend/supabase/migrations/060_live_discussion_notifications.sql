-- Live per-user notifications for discussion activity.
--
-- Migration 030 already writes one rolling forum_reply row per participant
-- per thread. This migration adds the precise, subject-level rows the app's
-- live toast and jump-to-answer need, without touching 030's rows:
--   forum_answer          an answer on your discussion
--   forum_reply_mine      a reply to your answer (or in your discussion)
--   forum_edited          an answer you are part of was edited
--   forum_reaction        a reaction on your answer
--   article_comment       a comment on your article
--   article_comment_edited  a comment on your article was edited
-- related_id carries "target:subject[:extra]" so the long-standing
-- unique(user_id, kind, related_id) still admits exactly one row per event,
-- and target_id/subject_id/actor_id/actor_name say the same thing in columns
-- the app can read directly. Recipients follow notifications_enabled and the
-- either-direction block rule (047), and nobody is notified of their own act.
--
-- forum_replies gains edited_at (set by trigger whenever the words change),
-- handed to the app through forum_reply_rows, forum_discussion() and
-- forum_edit_reply() so an edited answer can say so. Comments already carry
-- updated_at; its trigger here keeps it meaning "the words changed".
begin;

alter table public.user_notifications
  add column if not exists actor_id uuid references public.profiles (id) on delete set null,
  add column if not exists actor_name text not null default '',
  add column if not exists target_id text not null default '',
  add column if not exists subject_id text not null default '';

update public.user_notifications
   set target_id = related_id
 where target_id = ''
   and kind in ('forum_thread', 'forum_reply');

alter table public.forum_replies
  add column if not exists edited_at timestamptz;

create or replace view public.forum_reply_rows as
select r.id,r.discussion_id,r.parent_id,r.user_id as author_id,
  coalesce(nullif(btrim(r.author_name),''),nullif(btrim(p.name),''),'নিংশিং চে পাঠক') as author_name,
  coalesce(p.avatar_url,'') as author_avatar_url,r.body,r.status,r.created_at,
  (select count(*) from public.forum_reactions x where x.reply_id=r.id and x.kind='like') as like_count,
  (select count(*) from public.forum_reactions x where x.reply_id=r.id and x.kind='dislike') as dislike_count,
  (select count(*) from public.forum_reactions x where x.reply_id=r.id and x.kind='agree') as agree_count,
  r.is_official,
  r.edited_at
from public.forum_replies r
join public.forum_discussions d on d.id=r.discussion_id
left join public.profiles p on p.id=r.user_id
where r.status='Publish' and d.status='Publish' and public.forum_author_visible(r.user_id)
  and public.forum_author_visible(d.user_id);
revoke all on public.forum_reply_rows from public, anon, authenticated;

create or replace function public.forum_discussion(
  p_id uuid,
  p_count_view boolean default true,
  p_device_id text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $body$
declare
  row_data jsonb;
  key text := '';
  device text := nullif(btrim(coalesce(p_device_id, '')), '');
begin
  if p_count_view then
    perform public.content_view_record('forum', p_id, device, null);
  end if;
  select to_jsonb(v) into row_data
    from public.forum_discussion_rows v
   where v.id = p_id;
  if row_data is null then
    return null;
  end if;
  if auth.uid() is not null then
    key := auth.uid()::text;
  elsif length(coalesce(device, '')) >= 8 then
    key := md5('ningshingche-forum:' || device);
  end if;
  return jsonb_build_object(
    'discussion', row_data,
    'replies', coalesce((
      select jsonb_agg(to_jsonb(r) order by r.created_at)
      from (
        select * from (
          select v.id,
                 v.discussion_id,
                 v.parent_id,
                 v.author_id,
                 v.author_name,
                 v.author_avatar_url,
                 v.body,
                 v.created_at,
                 v.like_count,
                 v.dislike_count,
                 v.agree_count,
                 v.is_official,
                 v.edited_at,
                 false as is_deleted,
                 (v.author_id is not null and v.author_id = auth.uid()) as is_mine,
                 coalesce((select x.kind from public.forum_reactions x
                            where x.reply_id = v.id and x.reactor_key = key), '') as my_reaction
            from public.forum_reply_rows v
           where v.discussion_id = p_id and v.status = 'Publish'
          union all
          select r.id,
                 r.discussion_id,
                 r.parent_id,
                 r.user_id as author_id,
                 coalesce(nullif(btrim(r.author_name),''), nullif(btrim(p.name),''),'নিংশিং চে পাঠক') as author_name,
                 coalesce(p.avatar_url,'') as author_avatar_url,
                 '' as body,
                 r.created_at,
                 0 as like_count,
                 0 as dislike_count,
                 0 as agree_count,
                 r.is_official,
                 r.edited_at,
                 true as is_deleted,
                 (r.user_id is not null and r.user_id = auth.uid()) as is_mine,
                 '' as my_reaction
            from public.forum_replies r
            join public.forum_discussions d on d.id = r.discussion_id
            left join public.profiles p on p.id = r.user_id
           where r.discussion_id = p_id and r.status = 'Removed' and d.status = 'Publish'
             and public.forum_author_visible(r.user_id)
             and public.forum_author_visible(d.user_id)
        ) combined
        order by combined.created_at
        limit 300
      ) r
    ), '[]'::jsonb)
  );
end;
$body$;

grant execute on function public.forum_discussion(uuid, boolean, text) to anon, authenticated;

create or replace function public.forum_edit_reply(
  p_id uuid,
  p_body text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $body$
declare
  reply public.forum_replies%rowtype;
  clean_body text := btrim(coalesce(p_body, ''));
  key text := '';
begin
  if auth.uid() is null then
    raise exception 'editing an answer needs a signed-in reader'
      using errcode = '42501';
  end if;

  select * into reply from public.forum_replies r where r.id = p_id;

  if reply.id is null or reply.status <> 'Publish' then
    raise exception 'no such answer' using errcode = '22023';
  end if;

  -- The author, and only the author. A reader cannot edit an editorial answer
  -- (`user_id` is null) or anybody else's, and the dashboard's own moderation
  -- does not come through here — it has PostgREST and its policies for that.
  if reply.user_id is null or reply.user_id <> auth.uid() then
    raise exception 'an answer is edited by the reader who wrote it'
      using errcode = '42501';
  end if;

  if public.forum_text_units(public.forum_plain_text(clean_body)) < 1
     or char_length(public.forum_plain_text(clean_body)) > 4000 then
    raise exception 'a reply is at least 1 character (and at most 4000)'
      using errcode = '22023';
  end if;

  update public.forum_replies r
     set body = clean_body
   where r.id = p_id;

  key := auth.uid()::text;

  return (
    select to_jsonb(r)
    from (
      select v.id,
             v.discussion_id,
             v.parent_id,
             v.author_id,
             v.author_name,
             v.author_avatar_url,
             v.body,
             v.created_at,
             v.like_count,
             v.dislike_count,
             v.agree_count,
             v.is_official,
             v.edited_at,
             (v.author_id is not null and v.author_id = auth.uid()) as is_mine,
             coalesce((select x.kind from public.forum_reactions x
                        where x.reply_id = v.id and x.reactor_key = key), '') as my_reaction
        from public.forum_reply_rows v
       where v.id = p_id
    ) r
  );
end;
$body$;

-- The words changed: stamp it. Only a published answer can be "edited" in
-- the reader's eye — a removal rewrites status, not the record of editing.
create or replace function public.forum_replies_mark_edited()
returns trigger
language plpgsql
as $$
begin
  if new.status = 'Publish' and new.body is distinct from old.body then
    new.edited_at := timezone('utc', now());
  end if;
  return new;
end;
$$;

drop trigger if exists forum_replies_mark_edited on public.forum_replies;
create trigger forum_replies_mark_edited
  before update on public.forum_replies
  for each row execute function public.forum_replies_mark_edited();

create or replace function public.comments_mark_edited()
returns trigger
language plpgsql
as $$
begin
  if new.content is distinct from old.content then
    new.updated_at := timezone('utc', now());
  end if;
  return new;
end;
$$;

drop trigger if exists comments_mark_edited on public.comments;
create trigger comments_mark_edited
  before update on public.comments
  for each row execute function public.comments_mark_edited();

-- One door for every live notification: the recipient rules live here, so a
-- trigger only says who, what kind, and where it points.
create or replace function public.insert_live_notification(
  p_recipient uuid,
  p_actor uuid,
  p_kind text,
  p_title text,
  p_body text,
  p_related text,
  p_target text,
  p_subject text
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  actor_nm text;
begin
  if p_recipient is null then
    return;
  end if;
  if p_actor is not null and p_recipient = p_actor then
    return;
  end if;
  if not exists (
    select 1 from public.profiles p
     where p.id = p_recipient and p.notifications_enabled
  ) then
    return;
  end if;
  if p_actor is not null and exists (
    select 1 from public.user_blocks b
     where (b.blocker_id = p_recipient and b.blocked_id = p_actor)
        or (b.blocker_id = p_actor and b.blocked_id = p_recipient)
  ) then
    return;
  end if;
  if p_actor is not null then
    select nullif(btrim(coalesce(p.name, '')), '') into actor_nm
      from public.profiles p
     where p.id = p_actor;
  end if;
  insert into public.user_notifications
    (user_id, kind, title, body, related_id, actor_id, actor_name, target_id, subject_id)
  values
    (p_recipient, p_kind, p_title, left(coalesce(p_body, ''), 200), p_related,
     p_actor, coalesce(actor_nm, ''), p_target, p_subject)
  on conflict (user_id, kind, related_id) do nothing;
end;
$$;

revoke all on function public.insert_live_notification(uuid, uuid, text, text, text, text, text, text)
  from public, anon, authenticated;

-- A new answer reaches the discussion's author; a new reply also reaches the
-- author of the answer it replies to.
create or replace function public.notify_forum_reply_live()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  disc_author uuid;
  parent_author uuid;
  thread_title text;
  snippet text := left(regexp_replace(new.body, '<[^>]*>', ' ', 'g'), 160);
  rel text := new.discussion_id::text || ':' || new.id::text;
begin
  if new.status <> 'Publish' or new.user_id is null then
    return new;
  end if;
  select d.user_id, d.title into disc_author, thread_title
    from public.forum_discussions d
   where d.id = new.discussion_id;
  if new.parent_id is null then
    perform public.insert_live_notification(
      disc_author, new.user_id, 'forum_answer',
      'নতুন উত্তর: ' || left(coalesce(thread_title, ''), 100),
      snippet, rel, new.discussion_id::text, new.id::text);
  else
    select r.user_id into parent_author
      from public.forum_replies r
     where r.id = new.parent_id;
    perform public.insert_live_notification(
      parent_author, new.user_id, 'forum_reply_mine',
      'আপনার উত্তরে নতুন জবাব: ' || left(coalesce(thread_title, ''), 100),
      snippet, rel, new.discussion_id::text, new.id::text);
    perform public.insert_live_notification(
      disc_author, new.user_id, 'forum_reply_mine',
      'নতুন জবাব: ' || left(coalesce(thread_title, ''), 100),
      snippet, rel, new.discussion_id::text, new.id::text);
  end if;
  return new;
end;
$$;

drop trigger if exists forum_notify_reply_live on public.forum_replies;
create trigger forum_notify_reply_live
  after insert on public.forum_replies
  for each row execute function public.notify_forum_reply_live();

-- An edit reaches the same two people the original reached.
create or replace function public.notify_forum_reply_edited_live()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  disc_author uuid;
  parent_author uuid;
  thread_title text;
  rel text := new.discussion_id::text || ':' || new.id::text
    || ':e' || coalesce(extract(epoch from new.edited_at), extract(epoch from timezone('utc', now())))::bigint;
begin
  if old.status <> 'Publish' or new.status <> 'Publish'
     or new.body is not distinct from old.body or new.user_id is null then
    return new;
  end if;
  select d.user_id, d.title into disc_author, thread_title
    from public.forum_discussions d
   where d.id = new.discussion_id;
  if new.parent_id is not null then
    select r.user_id into parent_author
      from public.forum_replies r
     where r.id = new.parent_id;
  end if;
  perform public.insert_live_notification(
    parent_author, new.user_id, 'forum_edited',
    'উত্তর সম্পাদনা: ' || left(coalesce(thread_title, ''), 100),
    left(regexp_replace(new.body, '<[^>]*>', ' ', 'g'), 160),
    rel, new.discussion_id::text, new.id::text);
  perform public.insert_live_notification(
    disc_author, new.user_id, 'forum_edited',
    'উত্তর সম্পাদনা: ' || left(coalesce(thread_title, ''), 100),
    left(regexp_replace(new.body, '<[^>]*>', ' ', 'g'), 160),
    rel, new.discussion_id::text, new.id::text);
  return new;
end;
$$;

drop trigger if exists forum_notify_reply_edited_live on public.forum_replies;
create trigger forum_notify_reply_edited_live
  after update on public.forum_replies
  for each row execute function public.notify_forum_reply_edited_live();

-- A reaction (or a change of reaction) reaches the answer's author. Waiting
-- is the RPC's business (forum_react toggles); a row leaving is silence.
create or replace function public.notify_forum_reaction_live()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  reply_author uuid;
  disc_id uuid;
  thread_title text;
  word text := case new.kind when 'like' then 'পছন্দ' when 'dislike' then 'অপছন্দ' else 'সম্মত' end;
begin
  if new.user_id is null then
    return new;
  end if;
  if tg_op = 'UPDATE' and old.kind is not distinct from new.kind then
    return new;
  end if;
  select r.user_id, r.discussion_id, d.title
    into reply_author, disc_id, thread_title
    from public.forum_replies r
    join public.forum_discussions d on d.id = r.discussion_id
   where r.id = new.reply_id and r.status = 'Publish';
  if reply_author is null then
    return new;
  end if;
  perform public.insert_live_notification(
    reply_author, new.user_id, 'forum_reaction',
    'আপনার উত্তরে ' || word || ' প্রতিক্রিয়া: ' || left(coalesce(thread_title, ''), 80),
    left(coalesce(thread_title, ''), 160),
    disc_id::text || ':' || new.reply_id::text || ':' || new.user_id::text || ':' || new.kind,
    disc_id::text, new.reply_id::text);
  return new;
end;
$$;

drop trigger if exists forum_notify_reaction_live on public.forum_reactions;
create trigger forum_notify_reaction_live
  after insert or update on public.forum_reactions
  for each row execute function public.notify_forum_reaction_live();

-- A comment becomes visible (written published, or approved into Publish):
-- the article's author hears of it. An edit of a visible comment is its own
-- kind, with the edit's moment in the related id so a second edit is a
-- second notice.
create or replace function public.notify_article_comment_live()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  article_author uuid;
  article_title text;
begin
  if new.status <> 'Publish' then
    return new;
  end if;
  select b.user_id, b.title into article_author, article_title
    from public.submitted_blogs b
   where b.id = new.blog_id;
  if tg_op = 'INSERT' or old.status <> 'Publish' then
    perform public.insert_live_notification(
      article_author, new.user_id, 'article_comment',
      'নতুন মন্তব্য: ' || left(coalesce(article_title, ''), 100),
      left(coalesce(new.content, ''), 160),
      new.blog_id::text || ':' || new.id::text,
      new.blog_id::text, new.id::text);
  elsif new.content is distinct from old.content then
    perform public.insert_live_notification(
      article_author, new.user_id, 'article_comment_edited',
      'মন্তব্য সম্পাদনা: ' || left(coalesce(article_title, ''), 100),
      left(coalesce(new.content, ''), 160),
      new.blog_id::text || ':' || new.id::text
        || ':e' || coalesce(extract(epoch from new.updated_at), extract(epoch from timezone('utc', now())))::bigint,
      new.blog_id::text, new.id::text);
  end if;
  return new;
end;
$$;

drop trigger if exists article_comment_notify_live on public.comments;
create trigger article_comment_notify_live
  after insert or update on public.comments
  for each row execute function public.notify_article_comment_live();

notify pgrst, 'reload schema';

commit;
