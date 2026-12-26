-- A removed forum answer stays in its thread as its author's mark.
-- forum_discussion() (036) gains the Removed rows beside the Published
-- ones: body blanked, reactions zeroed, is_deleted set. The shared
-- forum_reply_rows view (047) is untouched, so home lists, profiles and
-- counts keep reading Publish only; replies_count already excludes
-- Removed (034). Answers under a removed one were folded onto its parent
-- by forum_delete_reply, so a tombstone never carries children.
begin;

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

notify pgrst, 'reload schema';
commit;
