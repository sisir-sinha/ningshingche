-- Being followed is itself a notification (063 told followers about new
-- articles; nobody told the followed reader). Two additions:
--
-- 1. user_follows_notify_new_follower: following a signed-in reader
--    (target_type 'user') writes one 'new_follower' live notification to
--    that reader through insert_live_notification (060), so the usual
--    guards hold — their own notifications switch, blocks, never to
--    self. actor is the follower (the app rebuilds "X followed you" from
--    kind + actor_name), target is also the follower, so tapping the
--    notice opens the follower's page. related_id is the follower id,
--    so the (user, kind, related) dedupe tells the reader once per
--    follower even across an unfollow/refollow pair.
--
-- 2. my_followers(): the signed-in reader's follower list for the
--    dashboard modal — follower id, display name, avatar, designation
--    and when they followed, newest first. profiles is select-own for
--    readers, so the list cannot be assembled from the tables; this
--    RPC returns only the caller's own followers (auth.uid()).
--
-- Additive and safe to run again.

begin;

create or replace function public.notify_new_follower()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if new.target_type is distinct from 'user' then
    return new;
  end if;

  perform public.insert_live_notification(
    new.target_id,
    new.follower_id,
    'new_follower',
    'নতুন অনুসারী',
    '',
    new.follower_id::text,
    new.follower_id::text,
    ''
  );

  return new;
end;
$$;

drop trigger if exists user_follows_notify_new_follower on public.user_follows;
create trigger user_follows_notify_new_follower
  after insert on public.user_follows
  for each row execute function public.notify_new_follower();

create or replace function public.my_followers()
returns table (
  follower_id uuid,
  full_name text,
  avatar_url text,
  designation text,
  followed_at timestamptz
)
language sql
stable
security definer
set search_path = public
as $$
  select
    f.follower_id,
    coalesce(
      nullif(btrim(concat_ws(' ', p.first_name, p.last_name)), ''),
      nullif(btrim(coalesce(p.name, '')), ''),
      ''
    ) as full_name,
    coalesce(p.avatar_url, '') as avatar_url,
    coalesce(p.designation, '') as designation,
    f.created_at as followed_at
  from public.user_follows f
  join public.profiles p on p.id = f.follower_id
  where f.target_type = 'user'
    and f.target_id = auth.uid()
  order by f.created_at desc
  limit 1000;
$$;

revoke all on function public.my_followers() from public;
grant execute on function public.my_followers() to authenticated;

notify pgrst, 'reload schema';

commit;
