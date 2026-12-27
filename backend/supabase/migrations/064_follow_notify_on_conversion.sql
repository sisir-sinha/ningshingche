-- 064_follow_notify_on_conversion.sql
-- Companion to 063. A submission can be linked to its published blog before
-- or after the blog row appears, so the follower notice also fires when
-- submitted_blogs.converted_blog_id is set on an already-published blog.
-- insert_live_notification dedupes on (user_id, kind, related_id), so the
-- two doors together still tell each follower exactly once.

create or replace function public.notify_followers_on_conversion()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  recip uuid;
  bstatus text;
  btitle text;
begin
  if new.converted_blog_id is null then
    return new;
  end if;
  if tg_op = 'UPDATE' and old.converted_blog_id is not null then
    return new;
  end if;

  select status, title into bstatus, btitle
    from public.blogs
   where id = new.converted_blog_id;
  if bstatus is distinct from 'Publish' then
    return new;
  end if;

  for recip in
    select f.follower_id
      from public.user_follows f
     where f.target_type = 'user' and f.target_id = new.user_id
  loop
    perform public.insert_live_notification(
      recip,
      new.user_id,
      'followed_article',
      'নতুন প্রবন্ধ প্রকাশিত হয়েছে',
      left(coalesce(nullif(btrim(btitle), ''), ''), 280),
      new.converted_blog_id::text,
      new.converted_blog_id::text,
      ''
    );
  end loop;

  return new;
end;
$$;

drop trigger if exists submitted_blogs_notify_followers on public.submitted_blogs;
create trigger submitted_blogs_notify_followers
  after insert or update of converted_blog_id on public.submitted_blogs
  for each row execute function public.notify_followers_on_conversion();
