-- A removed article comment stays in the thread as its author's mark:
-- status 'Deleted', readable by everyone, the words no longer shown.
-- Supersedes the hard delete of 056; the ownership check is unchanged.
-- Requires 006 (comments.user_id) and 056 (the RPC this reshapes).
begin;

create or replace function public.delete_my_article_comment(p_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $body$
declare
  target public.comments%rowtype;
begin
  if auth.uid() is null
     or coalesce(auth.jwt() ->> 'is_anonymous', 'false') = 'true' then
    raise exception 'removing a comment needs a signed-in reader'
      using errcode = '42501';
  end if;
  select * into target from public.comments c where c.id = p_id;
  if target.id is null then
    raise exception 'no such comment' using errcode = '22023';
  end if;
  if target.user_id is null or target.user_id <> auth.uid() then
    raise exception 'a comment is removed by the reader who wrote it'
      using errcode = '42501';
  end if;
  if target.status <> 'Deleted' then
    update public.comments c set status = 'Deleted' where c.id = target.id;
  end if;
  return jsonb_build_object('id', target.id);
end;
$body$;

revoke execute on function public.delete_my_article_comment(uuid) from public;
revoke execute on function public.delete_my_article_comment(uuid) from anon;
grant execute on function public.delete_my_article_comment(uuid) to authenticated;

-- The tombstone is public reading: everyone sees that a comment stood here
-- and is gone. The row's words stay in the table for the dashboard.
drop policy if exists comments_deleted_read on public.comments;
create policy comments_deleted_read on public.comments
  for select to anon, authenticated
  using (status = 'Deleted');

notify pgrst, 'reload schema';
commit;
