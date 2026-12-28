-- 067_reaction_kind.sql
-- A forum_reaction notice now carries WHICH reaction it was (like /
-- agree / dislike) in its own column, so the app can say "পছন্দ
-- প্রতিক্রিয়া" instead of a generic "প্রতিক্রিয়া" in the toast and the
-- tray. The kind was already the last segment of related_id; existing
-- rows are backfilled from it. The stamp wording aligns with the app's
-- reaction chips (পছন্দ / একমত / অপছন্দ).

alter table public.user_notifications
  add column if not exists reaction_kind text not null default '';

update public.user_notifications
   set reaction_kind = split_part(related_id, ':', 4)
 where kind = 'forum_reaction'
   and reaction_kind = ''
   and split_part(related_id, ':', 4) in ('like', 'agree', 'dislike');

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
  word text := case new.kind when 'like' then 'পছন্দ' when 'dislike' then 'অপছন্দ' else 'একমত' end;
  rel text;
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
  rel := disc_id::text || ':' || new.reply_id::text || ':' || new.user_id::text || ':' || new.kind;
  perform public.insert_live_notification(
    reply_author, new.user_id, 'forum_reaction',
    'আপনার উত্তরে ' || word || ' প্রতিক্রিয়া: ' || left(coalesce(thread_title, ''), 80),
    left(coalesce(thread_title, ''), 160),
    rel,
    disc_id::text, new.reply_id::text);
  update public.user_notifications
     set reaction_kind = new.kind
   where user_id = reply_author
     and kind = 'forum_reaction'
     and related_id = rel;
  return new;
end;
$$;
