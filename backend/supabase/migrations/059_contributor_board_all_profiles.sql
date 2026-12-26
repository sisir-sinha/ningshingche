-- The contributor board lists every profile, scored or not.
--
-- contributor_board (027, re-ranked in 035) kept only rows whose points for
-- the span were > 0, so a reader with no activity this month — or none at
-- all — never appeared on the board at all. The owner's board is the whole
-- community: everyone stands on it, the scorers first by points, the rest
-- below them at zero. Same body as 035 apart from the dropped filter; the
-- ordering (points, then articles, then songs, then oldest member) and the
-- 200-row ceiling are unchanged, as are both doors' grants (unchanged).
begin;

create or replace function public.contributor_board(
  p_limit integer default 20,
  p_month date default null,
  p_all boolean default false
)
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $body$
declare
  span date[];
  rows jsonb;
begin
  if coalesce(p_all, false) then
    span := array[null::date, null::date];
  else
    span := public.contributor_month_range(p_month);
  end if;

  select coalesce(jsonb_agg(entry order by rank), '[]'::jsonb) into rows
  from (
    select row_number() over (
             order by (score ->> 'points')::integer desc,
                      (score ->> 'articles')::integer desc,
                      (score ->> 'songs')::integer desc,
                      p.created_at asc
           ) as rank,
           jsonb_build_object(
             'user_id', p.id,
             'name', coalesce(nullif(btrim(p.name), ''), 'নিংশিং চে পাঠক'),
             'email', coalesce(p.email, ''),
             'avatar_url', coalesce(p.avatar_url, ''),
             'articles', score ->> 'articles',
             'songs', score ->> 'songs',
             'comments', score ->> 'comments',
             'views', score ->> 'views',
             'seconds', score ->> 'seconds',
             'points', (score ->> 'points')::integer
           ) as entry
    from public.profiles p
    cross join lateral (select public.contributor_score(p.id, span[1], span[2]) as score) s
    order by (score ->> 'points')::integer desc nulls last,
             (score ->> 'articles')::integer desc nulls last,
             (score ->> 'songs')::integer desc nulls last,
             p.created_at asc
    limit greatest(least(coalesce(p_limit, 200), 200), 1)
  ) board;

  return jsonb_build_object(
    'month_key', case when coalesce(p_all, false) then '' else to_char(span[1], 'YYYY-MM') end,
    'contributors', rows
  );
end;
$body$;

revoke all on function public.contributor_board(integer, date, boolean) from public;

notify pgrst, 'reload schema';
commit;
