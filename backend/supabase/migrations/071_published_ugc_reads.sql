-- Published-only reads and interactions for reader-submitted songs and forum
-- discussions. Run after 069_forum_discussion_approval.sql and
-- 070_ugc_admin_approval.sql. These functions are SECURITY DEFINER, so filtering
-- only the table RLS policy would not be sufficient.
begin;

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
      and t.status = 'Published'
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

create or replace function public.public_profile(p_user_id uuid)
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  person public.profiles%rowtype;
  span date[];
  month_points integer := 0;
  lifetime_points integer := 0;
  -- The views, and where they came from: 036's totals when it is installed, the
  -- item counters when it is not.
  totals jsonb;
  article_views bigint := 0;
  music_views bigint := 0;
  forum_views bigint := 0;
  visitors bigint := 0;
  minutes_listened bigint := 0;
begin
  select * into person from public.profiles where id = p_user_id;
  if person.id is null then
    return null;
  end if;

  -- Migration 026 may not have been pasted yet: ask whether the scoring
  -- functions are there instead of failing on a name that does not resolve.
  if to_regprocedure('public.contributor_score(uuid, date, date)') is not null
     and to_regprocedure('public.contributor_month_range(date)') is not null then
    execute 'select public.contributor_month_range(null)' into span;
    -- contributor_score answers with the whole block, not a number: the points
    -- are one key of it (`contributor_points_from` is where the weights live).
    execute format(
      'select (public.contributor_score(%L::uuid, %L::date, %L::date) ->> ''points'')::integer',
      p_user_id, span[1], span[2]
    ) into month_points;
    execute format(
      'select (public.contributor_score(%L::uuid, null, null) ->> ''points'')::integer',
      p_user_id
    ) into lifetime_points;
  end if;

  -- The views. Read, never recomputed: `user_view_totals` is the engine's own
  -- answer, so this page and the app's dashboard cannot show two different
  -- numbers for the same reader.
  if to_regprocedure('public.user_view_totals(uuid)') is not null then
    execute format('select public.user_view_totals(%L::uuid)', p_user_id) into totals;
  end if;

  if totals is null then
    -- 036 is not in yet. The counters on the item rows are the only record of
    -- views, and summing them is what the page did before this file — with the
    -- forum now included, and the article rule unchanged from 036's (every blog
    -- the reader's submissions became, not only the published ones).
    select coalesce(sum(b.views_count), 0) into article_views
      from public.submitted_blogs s
      join public.blogs b on b.id = s.converted_blog_id
     where s.user_id = person.id
       and b.status = any (array['Publish', 'Published']);
    select coalesce(sum(t.views_count), 0) into music_views
      from public.music_tracks t
     where t.user_id = person.id
     and t.status = 'Published';
    if to_regclass('public.forum_discussions') is not null then
      select coalesce(sum(d.views_count), 0) into forum_views
        from public.forum_discussions d
       where d.user_id = person.id
       and d.status = 'Publish';
    end if;
  else
    article_views := coalesce((totals ->> 'article_views')::bigint, 0);
    music_views := coalesce((totals ->> 'music_views')::bigint, 0);
    forum_views := coalesce((totals ->> 'forum_views')::bigint, 0);
    visitors := coalesce((totals ->> 'visitors')::bigint, 0);
    minutes_listened := coalesce((totals ->> 'minutes_listened')::bigint, 0);
  end if;

  return jsonb_build_object(
    'id', person.id,
    'name', coalesce(nullif(btrim(person.name), ''), 'নিংশিং চে পাঠক'),
    'avatar_url', coalesce(person.avatar_url, ''),
    'designation', coalesce(person.designation, ''),
    'address', coalesce(person.address, ''),
    'joined_at', person.created_at,
    'points', coalesce(lifetime_points, 0),
    'month_points', coalesce(month_points, 0),
    -- Everything counted, and the parts it is made of. `total_views` is added up
    -- here rather than in the app, so the headline and the split under it are the
    -- same arithmetic.
    'article_views', article_views,
    'music_views', music_views,
    'forum_views', forum_views,
    'total_views', article_views + music_views + forum_views,
    'visitors', visitors,
    'minutes_listened', minutes_listened,
    'articles', coalesce((
      select jsonb_agg(row_to_json(a)::jsonb)
      from (
        select b.id,
               b.title,
               b.slug,
               b.image,
               b.views_count,
               b.published_date,
               b.created_at,
               b.category_title
        from public.submitted_blogs s
        join public.blogs b on b.id = s.converted_blog_id
        where s.user_id = person.id
          and b.status = any (array['Publish', 'Published'])
        -- Most read first; the date only breaks a tie.
        order by b.views_count desc nulls last,
                 b.published_date desc nulls last,
                 b.created_at desc
        limit 60
      ) a
    ), '[]'::jsonb),
    'songs', coalesce((
      select jsonb_agg(row_to_json(m)::jsonb)
      from (
        select t.id,
               t.title,
               t.artist,
               t.album,
               t.genre,
               t.thumbnail_url,
               t.audio_url,
               t.file_storage_path,
               t.duration_seconds,
               t.love_count,
               t.views_count,
               t.created_at
        from public.music_tracks t
        where t.user_id = person.id
     and t.status = 'Published'
        order by t.views_count desc nulls last, t.created_at desc
        limit 120
      ) m
    ), '[]'::jsonb)
  );
end;
$$;

create or replace function public.profile_items(
  p_user_id uuid,
  p_kind text,
  p_limit integer default 5,
  p_offset integer default 0
)
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  kind text := lower(btrim(coalesce(p_kind, '')));
  span integer := greatest(least(coalesce(p_limit, 5), 50), 1);
  skip integer := greatest(coalesce(p_offset, 0), 0);
  total integer := 0;
  page jsonb := '[]'::jsonb;
begin
  if p_user_id is null then
    return jsonb_build_object('kind', kind, 'total', 0, 'items', '[]'::jsonb);
  end if;

  -- One call for the tabs: four totals, nothing loaded to count them.
  if kind = 'counts' then
    return jsonb_build_object(
      'kind', 'counts',
      'total', 0,
      'items', '[]'::jsonb,
      'totals', jsonb_build_object(
        'articles', (
          select count(*)
            from public.submitted_blogs s
            join public.blogs b on b.id = s.converted_blog_id
           where s.user_id = p_user_id and b.status = any (array['Publish', 'Published'])
        ),
        'songs', (
          select count(*) from public.music_tracks t where t.user_id = p_user_id
           and t.status = 'Published'
        ),
        'threads', case when to_regclass('public.forum_discussions') is null then 0 else (
          select count(*) from public.forum_discussions d
           where d.user_id = p_user_id and d.status = 'Publish'
        ) end,
        'answers', case when to_regclass('public.forum_replies') is null then 0 else (
          select count(*) from public.forum_replies r
          join public.forum_discussions d on d.id = r.discussion_id
           where r.user_id = p_user_id and r.status = 'Publish'
             and d.status = 'Publish'
        ) end
      )
    );
  end if;

  -- Articles: their submissions that became published blogs. `image` is what
  -- the column is; `thumbnail` answers the same thing under the name the app
  -- reads, so a page written against either one draws the picture.
  if kind = 'articles' then
    select count(*) into total
      from public.submitted_blogs s
      join public.blogs b on b.id = s.converted_blog_id
     where s.user_id = p_user_id and b.status = any (array['Publish', 'Published']);

    select coalesce(jsonb_agg(row_to_json(a)::jsonb), '[]'::jsonb) into page
      from (
        select b.id,
               b.title,
               b.slug,
               b.image,
               b.image as thumbnail,
               b.views_count,
               b.published_date,
               b.created_at,
               b.category_title
          from public.submitted_blogs s
          join public.blogs b on b.id = s.converted_blog_id
         where s.user_id = p_user_id
           and b.status = any (array['Publish', 'Published'])
         order by b.views_count desc nulls last,
                  b.published_date desc nulls last,
                  b.created_at desc
         limit span offset skip
      ) a;

  -- Songs: their own uploads, most played first.
  elsif kind = 'songs' then
    select count(*) into total from public.music_tracks t where t.user_id = p_user_id
           and t.status = 'Published';

    select coalesce(jsonb_agg(row_to_json(m)::jsonb), '[]'::jsonb) into page
      from (
        select t.id,
               t.title,
               t.artist,
               t.album,
               t.genre,
               t.thumbnail_url,
               t.audio_url,
               t.file_storage_path,
               t.duration_seconds,
               t.love_count,
               t.views_count,
               t.created_at
          from public.music_tracks t
         where t.user_id = p_user_id
           and t.status = 'Published'
         order by t.views_count desc nulls last, t.created_at desc
         limit span offset skip
      ) m;

  -- Threads: what they opened, newest first. Only if the forum exists — a
  -- database that has not run 029 answers with an empty page instead of an
  -- error, which is what a profile that has simply never been to the forum
  -- looks like anyway.
  elsif kind in ('threads', 'discussions') then
    kind := 'threads';
    if to_regclass('public.forum_discussion_rows') is not null then
      select count(*) into total
        from public.forum_discussion_rows v
       where v.author_id = p_user_id and v.status = 'Publish';

      select coalesce(jsonb_agg(row_to_json(x)::jsonb), '[]'::jsonb) into page
        from (
          select v.id,
                 v.title,
                 v.excerpt,
                 v.category_slug,
                 v.category_title,
                 v.views_count,
                 v.replies_count,
                 v.created_at,
                 v.cover_image_url,
                 v.is_official
            from public.forum_discussion_rows v
           where v.author_id = p_user_id and v.status = 'Publish'
           order by v.created_at desc
           limit span offset skip
        ) x;
    end if;

  -- Answers: the same, one row per answer, with the reactions it earned and the
  -- title of the thread it answers.
  elsif kind in ('answers', 'replies') then
    kind := 'answers';
    if to_regclass('public.forum_reply_rows') is not null
       and to_regclass('public.forum_discussions') is not null then
      select count(*) into total
        from public.forum_reply_rows v
        join public.forum_discussions d on d.id = v.discussion_id
       where v.author_id = p_user_id
         and v.status = 'Publish'
         and d.status = 'Publish';

      select coalesce(jsonb_agg(row_to_json(x)::jsonb), '[]'::jsonb) into page
        from (
          select v.id,
                 v.discussion_id,
                 d.title as discussion_title,
                 left(regexp_replace(v.body, '<[^>]*>', ' ', 'g'), 240) as excerpt,
                 v.body,
                 v.like_count,
                 v.dislike_count,
                 v.agree_count,
                 v.status,
                 v.created_at
            from public.forum_reply_rows v
            join public.forum_discussions d on d.id = v.discussion_id
           where v.author_id = p_user_id
             and v.status = 'Publish'
             and d.status = 'Publish'
           order by v.created_at desc
           limit span offset skip
        ) x;
    end if;
  else
    raise exception 'a profile page holds articles, songs, threads or answers — not %', coalesce(p_kind, '')
      using errcode = '22023';
  end if;

  return jsonb_build_object('kind', kind, 'total', coalesce(total, 0), 'items', page);
end;
$$;

create or replace function public.music_listened_seconds(p_track_id uuid)
returns bigint
language sql stable security definer
set search_path = pg_catalog, public
as $$
  select coalesce(sum(greatest(v.seconds_listened, 0)), 0)::bigint
  from public.content_views v
  where v.content_type = 'music' and v.content_id = p_track_id
    and exists (select 1 from public.music_tracks t where t.id = v.content_id and t.status = 'Published')
$$;

create or replace function public.toggle_music_love(
  p_track_id uuid,
  p_device_id text,
  p_loved boolean
)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
  identity uuid;
  device text;
  remaining integer;
begin
  device := nullif(btrim(coalesce(p_device_id, '')), '');
  identity := auth.uid();

  if identity is null then
    if device is null or length(device) < 8 then
      raise exception 'a device id of at least 8 characters is required to love a track without an account'
        using errcode = '22023';
    end if;
    -- Same device id -> same uuid -> same row, so a guest's love is idempotent
    -- and can be withdrawn again with the same call.
    identity := md5('ningshingche:' || device)::uuid;
  end if;

  if not exists (
    select 1 from public.music_tracks t where t.id = p_track_id and t.status = 'Published'
  ) then
    raise exception 'no such published track' using errcode = '22023';
  end if;

  if p_loved then
    insert into public.music_loves (track_id, user_id)
    values (p_track_id, identity)
    on conflict (track_id, user_id) do nothing;
  else
    delete from public.music_loves
    where track_id = p_track_id and user_id = identity;
  end if;

  select t.love_count into remaining
  from public.music_tracks t
  where t.id = p_track_id;

  -- Fresh, trigger-computed count so the client never has to guess.
  return coalesce(remaining, 0);
end;
$$;

create or replace function public.content_view_record(
  p_type text,
  p_id uuid,
  p_device_id text default null,
  p_seconds integer default null
)
returns bigint
language plpgsql
security definer
set search_path = public
as $$
declare
  kind text := lower(btrim(coalesce(p_type, '')));
  device text := nullif(btrim(coalesce(p_device_id, '')), '');
  account uuid := auth.uid();
  viewer text;
  visitor text;
  heard integer := greatest(coalesce(p_seconds, 0), 0);
  needed integer := 0;
  duration integer := 0;
  visit_id bigint;
  total bigint;
begin
  -- Seconds are a music column. A caller that sends them for an article or a
  -- thread is ignored rather than allowed to inflate minutes listened.
  if kind <> 'music' then
    heard := 0;
  end if;

  if kind not in ('blog', 'music', 'forum') then
    raise exception 'unknown content type: %', coalesce(p_type, '')
      using errcode = '22023';
  end if;
  if p_id is null then
    raise exception 'a content id is required' using errcode = '22023';
  end if;
  if (kind = 'music' and not exists (
        select 1 from public.music_tracks t where t.id = p_id and t.status = 'Published'
      )) or (kind = 'blog' and not exists (
        select 1 from public.blogs b where b.id = p_id and b.status = 'Publish'
      )) or (kind = 'forum' and not exists (
        select 1 from public.forum_discussions d where d.id = p_id and d.status = 'Publish'
      )) then
    raise exception 'content is not published' using errcode = '22023';
  end if;

  viewer := coalesce(
    account::text,
    'device:' || md5('ningshingche:view:' || coalesce(device, 'anonymous'))
  );
  visitor := case when account is null then 'guest' else 'registered' end;

  -- The newest counted view of this item by this viewer, if it is still the same
  -- visit.
  select v.id into visit_id
    from public.content_views v
   where v.content_type = kind
     and v.content_id = p_id
     and v.viewer_key = viewer
     and v.created_at > timezone('utc', now()) - public.content_view_visit_window()
   order by v.created_at desc
   limit 1;

  if visit_id is not null then
    -- The same visit: no new view, but listening keeps adding up, so a reader who
    -- plays a song through twice inside one sitting reports twice and is counted
    -- once, with both halves of the listening in the total.
    if kind = 'music' and heard > 0 then
      update public.content_views
         set seconds_listened = coalesce(seconds_listened, 0) + heard
       where id = visit_id;
    end if;
  else
    if kind = 'music' then
      select coalesce(m.duration_seconds, 0) into duration
        from public.music_tracks m
       where m.id = p_id;
      needed := public.music_valid_seconds(duration);
    end if;

    -- A new visit — and for a song, only if it was listened to.
    if kind <> 'music' or heard >= needed then
      insert into public.content_views (content_type, content_id, viewer_key, viewer_kind, seconds_listened)
      values (
        kind,
        p_id,
        viewer,
        visitor,
        case when kind = 'music' then heard else null end
      );
    end if;
  end if;

  if kind = 'blog' then
    select b.views_count into total from public.blogs b where b.id = p_id;
  elsif kind = 'music' then
    select m.views_count into total from public.music_tracks m where m.id = p_id;
  else
    select d.views_count into total from public.forum_discussions d where d.id = p_id;
  end if;

  return coalesce(total, 0);
end;
$$;
    create or replace function public.contributor_score(
      p_user_id uuid,
      p_from date default null,
      p_to date default null
    )
    returns jsonb
    language sql
    stable
    security definer
    set search_path = public
    as $body$
      with article_count as (
        select count(*)::integer as n
        from public.submitted_blogs s
        join public.blogs b on b.id = s.converted_blog_id
        where s.user_id = p_user_id
          and b.status = any (array['Publish', 'Published'])
          and (p_from is null or coalesce(b.published_date, (b.created_at at time zone 'utc')::date) >= p_from)
          and (p_to is null or coalesce(b.published_date, (b.created_at at time zone 'utc')::date) < p_to)
      ),
      song_count as (
        select count(*)::integer as n
        from public.music_tracks t
        where t.user_id = p_user_id
          and t.status = 'Published'
          and (p_from is null or (t.created_at at time zone 'utc')::date >= p_from)
          and (p_to is null or (t.created_at at time zone 'utc')::date < p_to)
      ),
      comment_count as (
        select count(*)::integer as n
        from public.comments c
        where c.user_id = p_user_id
          and c.status = 'Publish'
          and (p_from is null or (c.created_at at time zone 'utc')::date >= p_from)
          and (p_to is null or (c.created_at at time zone 'utc')::date < p_to)
      ),
      view_count as (
        select count(*)::bigint as n
        from public.content_views v
        where (p_from is null or (v.created_at at time zone 'utc')::date >= p_from)
          and (p_to is null or (v.created_at at time zone 'utc')::date < p_to)
          and (
            (v.content_type = 'music' and exists (
              select 1 from public.music_tracks t
              where t.id = v.content_id and t.user_id = p_user_id
                and t.status = 'Published'))
            or
            (v.content_type = 'blog' and exists (
              select 1 from public.submitted_blogs sb
              join public.blogs b on b.id = sb.converted_blog_id
              where sb.converted_blog_id = v.content_id and sb.user_id = p_user_id
                and b.status = 'Publish'))
          )
      ),
      time_count as (
        select coalesce(sum(a.seconds), 0)::integer as n
        from public.reader_activity a
        where a.user_id = p_user_id
          and (p_from is null or a.day >= p_from)
          and (p_to is null or a.day < p_to)
      ),
      discussion_count as (
        select count(*)::integer as n
        from public.forum_discussions d
        where d.user_id = p_user_id
          and d.status = 'Publish'
          and (p_from is null or (d.created_at at time zone 'utc')::date >= p_from)
          and (p_to is null or (d.created_at at time zone 'utc')::date < p_to)
      ),
      forum_reply_count as (
        select count(*)::integer as n
        from public.forum_replies r
        join public.forum_discussions d on d.id = r.discussion_id
        where r.user_id = p_user_id
          and r.status = 'Publish'
          and d.status = 'Publish'
          and (p_from is null or (r.created_at at time zone 'utc')::date >= p_from)
          and (p_to is null or (r.created_at at time zone 'utc')::date < p_to)
      ),
      reaction_count as (
        select count(*)::integer as n
        from public.forum_reactions x
        join public.forum_replies r on r.id = x.reply_id
        join public.forum_discussions d on d.id = r.discussion_id
        where r.user_id = p_user_id
          and r.status = 'Publish'
          and d.status = 'Publish'
          and x.kind in ('like', 'agree')
          and (p_from is null or (x.created_at at time zone 'utc')::date >= p_from)
          and (p_to is null or (x.created_at at time zone 'utc')::date < p_to)
      )
      select jsonb_build_object(
        'articles', article_count.n,
        'songs', song_count.n,
        'comments', comment_count.n,
        'views', view_count.n,
        'seconds', time_count.n,
        'discussions', discussion_count.n,
        'replies', forum_reply_count.n,
        'reactions', reaction_count.n,
        'points', public.contributor_points_from(
          article_count.n, song_count.n, comment_count.n, view_count.n, time_count.n
        ) + public.contributor_forum_points_from(
          discussion_count.n, forum_reply_count.n, reaction_count.n
        )
      )
      from article_count, song_count, comment_count, view_count, time_count,
           discussion_count, forum_reply_count, reaction_count;
    $body$;

drop function if exists public.user_view_series(uuid, integer);

create or replace function public.user_view_series(
  p_user_id uuid,
  p_days integer default 30
)
returns table (day date, views bigint, visitors bigint, minutes_listened bigint)
language sql
stable
security definer
set search_path = public
as $$
  with span as (
    select generate_series(
      (timezone('utc', now())::date - (greatest(coalesce(p_days, 30), 1) - 1)),
      timezone('utc', now())::date,
      interval '1 day'
    )::date as day
  )
  select s.day,
         count(v.id)::bigint,
         count(distinct v.viewer_key)::bigint,
         (coalesce(sum(v.seconds_listened), 0) / 60)::bigint
  from span s
  left join public.content_views v
    on (v.created_at at time zone 'utc')::date = s.day
   and (
     (v.content_type = 'music' and exists (
        select 1 from public.music_tracks t
        where t.id = v.content_id and t.user_id = p_user_id
          and t.status = 'Published'))
     or
     (v.content_type = 'blog' and exists (
        select 1 from public.submitted_blogs sb
        join public.blogs b on b.id = sb.converted_blog_id
        where sb.converted_blog_id = v.content_id and sb.user_id = p_user_id
          and b.status = 'Publish'))
     or
     (v.content_type = 'forum' and exists (
        select 1 from public.forum_discussions d
        where d.id = v.content_id and d.user_id = p_user_id
          and d.status = 'Publish'))
   )
  group by s.day
  order by s.day;
$$;

create or replace function public.user_view_totals(p_user_id uuid)
returns jsonb
language sql
stable
security definer
set search_path = public
as $$
  with mine as (
    -- Everything this reader published: the blogs their submissions became, the
    -- songs they uploaded, the threads they started.
    select b.id from public.blogs b
     where b.status = 'Publish'
       and exists (
       select 1 from public.submitted_blogs sb
        where sb.converted_blog_id = b.id and sb.user_id = p_user_id)
    union all
    select t.id from public.music_tracks t where t.user_id = p_user_id and t.status = 'Published'
    union all
    select d.id from public.forum_discussions d where d.user_id = p_user_id and d.status = 'Publish'
  ),
  counted as (
    select v.content_id,
           count(*) filter (where v.viewer_kind = 'registered') as registered,
           count(*) filter (where v.viewer_kind = 'guest') as guest,
           coalesce(sum(v.seconds_listened), 0) as seconds_listened
      from public.content_views v
     group by v.content_id
  )
  select jsonb_build_object(
    -- The item rows' own totals, which is what the dashboard lists beside them.
    'article_views', (
      select coalesce(sum(b.views_count), 0) from public.blogs b
       where b.status = 'Publish'
         and exists (
         select 1 from public.submitted_blogs sb
          where sb.converted_blog_id = b.id and sb.user_id = p_user_id)),
    'music_views', (
      select coalesce(sum(t.views_count), 0) from public.music_tracks t
       where t.user_id = p_user_id and t.status = 'Published'),
    'forum_views', (
      select coalesce(sum(d.views_count), 0) from public.forum_discussions d
       where d.user_id = p_user_id and d.status = 'Publish'),
    -- …and the split and the listening, which only the views themselves know.
    'visitors', (
      select count(distinct v.viewer_key) from public.content_views v
       where v.content_id in (select id from mine)),
    'registered_views', (
      select coalesce(sum(c.registered), 0) from counted c
       where c.content_id in (select id from mine)),
    'guest_views', (
      select coalesce(sum(c.guest), 0) from counted c
       where c.content_id in (select id from mine)),
    -- Cast on purpose: `sum` of a bigint is numeric, and numeric division would
    -- answer 1.83 where the app reads a whole number of minutes.
    'minutes_listened', (
      select (coalesce(sum(c.seconds_listened), 0) / 60)::bigint from counted c
       where c.content_id in (select id from mine))
  );
$$;

create or replace function public.view_stats(p_type text, p_id uuid)
returns jsonb
language sql
stable
security definer
set search_path = public
as $$
  select jsonb_build_object(
    'views', count(*),
    'visitors', count(distinct v.viewer_key),
    'registered', count(*) filter (where v.viewer_kind = 'registered'),
    'guest', count(*) filter (where v.viewer_kind = 'guest'),
    'minutes_listened', (coalesce(sum(v.seconds_listened), 0) / 60)::bigint
  )
  from public.content_views v
  where v.content_type = lower(btrim(coalesce(p_type, '')))
    and v.content_id = p_id
    and (
      (v.content_type = 'blog' and exists (
        select 1 from public.blogs b where b.id = v.content_id and b.status = 'Publish'
      ))
      or (v.content_type = 'music' and exists (
        select 1 from public.music_tracks t where t.id = v.content_id and t.status = 'Published'
      ))
      or (v.content_type = 'forum' and exists (
        select 1 from public.forum_discussions d where d.id = v.content_id and d.status = 'Publish'
      ))
    );
$$;

create or replace function public.forum_overview(
  p_limit integer default 20,
  p_order text default 'recent'
)
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  wanted text := lower(btrim(coalesce(p_order, 'recent')));
  room_limit integer := greatest(least(coalesce(p_limit, 20), 50), 1);
begin
  if wanted not in ('recent', 'popular', 'official') then
    wanted := 'recent';
  end if;

  return (
    select jsonb_build_object(
      'order', wanted,
      'categories', coalesce((
        select jsonb_agg(to_jsonb(c) order by c.position, c.title)
        from (
          select k.id,
                 k.slug,
                 k.title,
                 k.description,
                 k.position,
                 (select count(*) from public.forum_discussions d
                   where d.category_id = k.id and d.status = 'Publish') as discussions,
                 (select count(*) from public.forum_replies r
                    join public.forum_discussions d2 on d2.id = r.discussion_id
                   where d2.category_id = k.id and d2.status = 'Publish'
                     and r.status = 'Publish') as replies
            from public.forum_categories k
        ) c
      ), '[]'::jsonb),
      'latest', coalesce((
        select jsonb_agg(to_jsonb(x))
        from (
          select v.*
            from public.forum_discussion_rows v
           where v.status = 'Publish'
             and (wanted <> 'official' or v.is_official)
           order by
             case when wanted = 'popular' then v.replies_count end desc nulls last,
             case when wanted = 'popular' then v.views_count end desc nulls last,
             coalesce(v.last_reply_at, v.created_at) desc,
             v.created_at desc
           limit room_limit
        ) x
      ), '[]'::jsonb),
      'total_discussions', (
        select count(*) from public.forum_discussions where status = 'Publish'
      ),
      'total_replies', (
        select count(*)
        from public.forum_replies r
        join public.forum_discussions d on d.id = r.discussion_id
        where d.status = 'Publish' and r.status = 'Publish'
      ),
      'official_count', (
        select count(*) from public.forum_discussions
         where status = 'Publish' and is_official
      )
    )
  );
end;
$$;

create or replace function public.forum_activity(
  p_user_id uuid,
  p_limit integer default 20
)
returns jsonb
language sql
stable
security definer
set search_path = public
as $$
  with me as (
    select p.id from public.profiles p where p.id = p_user_id
  ),
  room as (
    select greatest(least(coalesce(p_limit, 20), 50), 1) as n
  )
  select case when (select count(*) from me) = 0 then null else jsonb_build_object(
    'user_id', p_user_id,
    'counts', jsonb_build_object(
      'discussions', (
        select count(*) from public.forum_discussions d
         where d.user_id = p_user_id and d.status = 'Publish'
      ),
      'replies', (
        select count(*)
        from public.forum_replies r
        join public.forum_discussions d on d.id = r.discussion_id
        where r.user_id = p_user_id and d.status = 'Publish' and r.status = 'Publish'
      ),
      'reactions', (
        select count(*) from public.forum_reactions x
          join public.forum_replies r on r.id = x.reply_id
          join public.forum_discussions d on d.id = r.discussion_id
         where r.user_id = p_user_id
           and d.status = 'Publish'
           and r.status = 'Publish'
           and x.kind in ('like', 'agree')
      )
    ),
    'discussions', coalesce((
      select jsonb_agg(to_jsonb(d))
      from (
        select v.id,
               v.title,
               v.category_slug,
               v.category_title,
               v.excerpt,
               v.views_count,
               v.replies_count,
               v.last_reply_at,
               v.created_at
          from public.forum_discussion_rows v
         where v.author_id = p_user_id and v.status = 'Publish'
         order by v.created_at desc
         limit (select n from room)
      ) d
    ), '[]'::jsonb),
    'replies', coalesce((
      select jsonb_agg(to_jsonb(r))
      from (
        select x.id,
               x.discussion_id,
               t.title as discussion_title,
               left(regexp_replace(x.body, '<[^>]*>', ' ', 'g'), 240) as excerpt,
               x.like_count,
               x.dislike_count,
               x.agree_count,
               x.created_at
          from public.forum_reply_rows x
          join public.forum_discussions t on t.id = x.discussion_id
         where x.author_id = p_user_id
           and x.status = 'Publish'
           and t.status = 'Publish'
         order by x.created_at desc
         limit (select n from room)
      ) r
    ), '[]'::jsonb)
  ) end;
$$;

create or replace function public.forum_react(
  p_reply_id uuid,
  p_kind text,
  p_device_id text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  target public.forum_replies%rowtype;
  key text;
  clean text := lower(btrim(coalesce(p_kind, '')));
  existing text;
begin
  if clean not in ('like', 'dislike', 'agree') then
    raise exception 'a reaction is like, dislike or agree' using errcode = '22023';
  end if;

  select r.* into target
    from public.forum_replies r
    join public.forum_discussions d on d.id = r.discussion_id
   where r.id = p_reply_id and d.status = 'Publish';
  if target.id is null or target.status <> 'Publish' then
    raise exception 'no such reply' using errcode = '22023';
  end if;

  key := public.forum_reactor_key(p_device_id);

  select x.kind into existing
    from public.forum_reactions x
   where x.reply_id = p_reply_id and x.reactor_key = key;

  if existing = clean then
    delete from public.forum_reactions x
     where x.reply_id = p_reply_id and x.reactor_key = key;
  else
    insert into public.forum_reactions (reply_id, reactor_key, user_id, kind)
    values (p_reply_id, key, auth.uid(), clean)
    on conflict (reply_id, reactor_key) do update
      set kind = excluded.kind,
          user_id = excluded.user_id,
          created_at = timezone('utc', now());
  end if;

  return (
    select jsonb_build_object(
      'reply_id', p_reply_id,
      'likes', count(*) filter (where x.kind = 'like'),
      'dislikes', count(*) filter (where x.kind = 'dislike'),
      'agrees', count(*) filter (where x.kind = 'agree'),
      'mine', coalesce(max(x.kind) filter (where x.reactor_key = key), '')
    )
    from public.forum_reactions x
    where x.reply_id = p_reply_id
  );
end;
$$;

revoke all on function public.music_discovery(text, integer, integer, text, timestamptz) from public;
grant execute on function public.music_discovery(text, integer, integer, text, timestamptz) to anon, authenticated;
revoke all on function public.public_profile(uuid) from public;
grant execute on function public.public_profile(uuid) to anon, authenticated;
revoke all on function public.profile_items(uuid, text, integer, integer) from public;
grant execute on function public.profile_items(uuid, text, integer, integer) to anon, authenticated;
revoke all on function public.music_listened_seconds(uuid) from public;
grant execute on function public.music_listened_seconds(uuid) to anon, authenticated;
revoke all on function public.toggle_music_love(uuid, text, boolean) from public;
grant execute on function public.toggle_music_love(uuid, text, boolean) to anon, authenticated;
revoke all on function public.content_view_record(text, uuid, text, integer) from public;
grant execute on function public.content_view_record(text, uuid, text, integer) to anon, authenticated;

revoke all on function public.forum_overview(integer, text) from public;
grant execute on function public.forum_overview(integer, text) to anon, authenticated;
revoke all on function public.forum_activity(uuid, integer) from public;
grant execute on function public.forum_activity(uuid, integer) to anon, authenticated;
revoke all on function public.forum_react(uuid, text, text) from public;
grant execute on function public.forum_react(uuid, text, text) to anon, authenticated;

revoke all on function public.contributor_score(uuid, date, date) from public;
grant execute on function public.contributor_score(uuid, date, date) to anon, authenticated;
revoke all on function public.user_view_series(uuid, integer) from public;
grant execute on function public.user_view_series(uuid, integer) to anon, authenticated;
revoke all on function public.user_view_totals(uuid) from public;
grant execute on function public.user_view_totals(uuid) to anon, authenticated;
revoke all on function public.view_stats(text, uuid) from public;
grant execute on function public.view_stats(text, uuid) to anon, authenticated;

notify pgrst, 'reload schema';
commit;
