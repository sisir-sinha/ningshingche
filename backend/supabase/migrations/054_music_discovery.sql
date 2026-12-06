-- STAGED: deploy only after backup, permission review and testing on staging.
-- Public song discovery: no listener IDs, view events, or private profiles leave
-- these functions. Existing music_tracks RLS remains authoritative.
begin;

create or replace function public.music_listened_seconds(p_track_id uuid)
returns bigint
language sql stable security definer
set search_path = pg_catalog, public
as $$
  select coalesce(sum(greatest(v.seconds_listened, 0)), 0)::bigint
  from public.content_views v
  where v.content_type = 'music' and v.content_id = p_track_id
$$;
revoke all on function public.music_listened_seconds(uuid) from public;
grant execute on function public.music_listened_seconds(uuid) to anon, authenticated;

-- A fresh random seed per page refresh gives a weighted shuffle. New tracks
-- are in a separate first tier for 24 hours from created_at. For older songs,
-- an exponential race gives higher weight to views, audio minutes and loves;
-- logarithms prevent a single large number from dominating forever. Ties have
-- an ID tiebreaker. The seed and server timestamp are carried across pages.
-- Metrics may change while browsing: offset pagination can still shift if
-- views/loves/listening totals change; the client removes duplicate IDs.
create or replace function public.music_discovery(
  p_seed text,
  p_limit integer default 10,
  p_offset integer default 0,
  p_query text default '',
  p_snapshot timestamptz default null
)
returns table(
  id uuid, title text, artist text, album text, genre text, description text,
  thumbnail_url text, audio_url text, file_provider text, file_storage_path text,
  duration_seconds integer, file_size_mb numeric, sort_order integer, created_at timestamptz,
  lyrics text, video_link text, user_id uuid, artist_image text, artist_description text,
  album_image text, album_description text, love_count integer, uploader_name text,
  views_count bigint, ranking_snapshot timestamptz
)
language sql stable security invoker
set search_path = pg_catalog, public
as $$
  with request as (
    select least(coalesce(p_snapshot, statement_timestamp()), statement_timestamp()) as snapshot_at,
           left(coalesce(p_seed, ''), 80) as seed,
           regexp_split_to_array(trim(left(coalesce(p_query, ''), 200)), '\s+') as terms
  ), candidates as materialized (
    select t.id, t.title, t.artist, t.album, t.genre, t.description,
           t.thumbnail_url, t.audio_url, t.file_provider, t.file_storage_path,
           t.duration_seconds, t.file_size_mb, t.sort_order, t.created_at,
           t.lyrics, t.video_link, t.user_id, t.artist_image, t.artist_description,
           t.album_image, t.album_description, t.love_count, t.uploader_name, t.views_count,
           r.snapshot_at, public.music_listened_seconds(t.id) as seconds,
           ((('x' || substr(md5(r.seed || t.id::text), 1, 8))::bit(32)::bigint + 1)::double precision
             / 4294967297.0) as draw
    from public.music_tracks t
    cross join request r
    where t.created_at <= r.snapshot_at
      and not exists (
        select 1 from unnest(r.terms) with ordinality as w(term, n)
        where w.n <= 4 and w.term <> ''
          and strpos(lower(concat_ws(' ', t.title, t.artist, t.album, t.genre, t.description, t.lyrics)),
                     lower(w.term)) = 0
      )
  )
  select c.id, c.title, c.artist, c.album, c.genre, c.description,
    c.thumbnail_url, c.audio_url, c.file_provider, c.file_storage_path,
    c.duration_seconds, c.file_size_mb, c.sort_order, c.created_at,
    c.lyrics, c.video_link, c.user_id, c.artist_image, c.artist_description,
    c.album_image, c.album_description, c.love_count, c.uploader_name,
    c.views_count, c.snapshot_at
  from candidates c
  order by
    case when c.created_at >= c.snapshot_at - interval '24 hours' then 0 else 1 end,
    -ln(c.draw) / (1.0 + ln(1.0 + greatest(coalesce(c.views_count, 0), 0))
      + ln(1.0 + greatest(c.seconds, 0) / 60.0)
      + ln(1.0 + greatest(coalesce(c.love_count, 0), 0))) asc,
    c.id asc
  limit greatest(1, least(coalesce(p_limit, 10), 10))
  offset greatest(0, least(coalesce(p_offset, 0), 100000))
$$;
revoke all on function public.music_discovery(text, integer, integer, text, timestamptz) from public;
grant execute on function public.music_discovery(text, integer, integer, text, timestamptz) to anon, authenticated;
commit;
