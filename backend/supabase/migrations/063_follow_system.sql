-- 063_follow_system.sql
-- A reader can follow another reader (an app account) or an editorial author
-- (public.authors). When a new article becomes published, every follower is
-- told at once through the live channel (060): one notification per reader,
-- written by insert_live_notification so the usual guards hold (their own
-- notifications switch, blocks, never to the author of the piece).
--
-- The two follow target kinds live in one column because the app asks one
-- question everywhere: "am I following this?" — and because a blog's author
-- side has two doors: the editorial author on blogs.author_id, and the
-- reader whose submission became the post (submitted_blogs.user_id via
-- converted_blog_id, the same door 062 uses for article comments).

create table if not exists public.user_follows (
  follower_id uuid not null references auth.users (id) on delete cascade,
  target_type text not null check (target_type in ('user', 'author')),
  target_id uuid not null,
  created_at timestamptz not null default now(),
  primary key (follower_id, target_type, target_id)
);

create index if not exists user_follows_target_idx
  on public.user_follows (target_type, target_id);

alter table public.user_follows enable row level security;

drop policy if exists "follows are readable by signed-in readers" on public.user_follows;
create policy "follows are readable by signed-in readers"
  on public.user_follows for select
  to authenticated
  using (true);

drop policy if exists "a reader creates only their own follows" on public.user_follows;
create policy "a reader creates only their own follows"
  on public.user_follows for insert
  to authenticated
  with check (follower_id = auth.uid());

drop policy if exists "a reader removes only their own follows" on public.user_follows;
create policy "a reader removes only their own follows"
  on public.user_follows for delete
  to authenticated
  using (follower_id = auth.uid());

grant select, insert, delete on public.user_follows to authenticated;

-- A newly published article reaches the followers of its editorial author
-- and of the reader who submitted it. The helper dedupes on
-- (user_id, kind, related_id), so a reader following both is told once.
create or replace function public.notify_followers_new_article()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  actor uuid;
  recip uuid;
begin
  if new.status is distinct from 'Publish' then
    return new;
  end if;
  if tg_op = 'UPDATE' and old.status = 'Publish' then
    return new;
  end if;

  select sb.user_id into actor
    from public.submitted_blogs sb
   where sb.converted_blog_id = new.id
   limit 1;

  for recip in
    select distinct f.follower_id
      from public.user_follows f
     where (f.target_type = 'author' and f.target_id = new.author_id)
        or (f.target_type = 'user' and actor is not null and f.target_id = actor)
  loop
    perform public.insert_live_notification(
      recip,
      actor,
      'followed_article',
      'নতুন প্রবন্ধ প্রকাশিত হয়েছে',
      left(coalesce(nullif(btrim(new.title), ''), ''), 280),
      new.id::text,
      new.id::text,
      ''
    );
  end loop;

  return new;
end;
$$;

drop trigger if exists blogs_notify_followers on public.blogs;
create trigger blogs_notify_followers
  after insert or update of status on public.blogs
  for each row execute function public.notify_followers_new_article();
