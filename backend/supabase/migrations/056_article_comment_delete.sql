-- A signed-in reader may remove their own article comment.
-- Mirrors forum_delete_reply (034): the reader's own words, and nobody else's.
-- The only DELETE policy on public.comments is the dashboard staff one
-- (comments_dashboard_delete), so ordinary readers take this RPC instead:
-- SECURITY DEFINER, ownership checked inside, one row removed.
-- Requires migration 006 (comments.user_id).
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
  delete from public.comments c where c.id = target.id;
  return jsonb_build_object('id', target.id);
end;
$body$;

revoke execute on function public.delete_my_article_comment(uuid) from public;
revoke execute on function public.delete_my_article_comment(uuid) from anon;
grant execute on function public.delete_my_article_comment(uuid) to authenticated;

notify pgrst, 'reload schema';
commit;
