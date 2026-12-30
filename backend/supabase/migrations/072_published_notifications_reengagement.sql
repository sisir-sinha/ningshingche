-- Published-work notices and the re-engagement sweep.
--
-- 1. When a reader's own work goes public — a forum discussion approved
--    (069), an uploaded song approved (070), or a submitted article
--    approved into a published blog (003) — the author gets one
--    user_notifications row. The 066 trigger turns that row into an FCM
--    push, and the app's bell/live host shows it in-app, so the author
--    hears about the publication both ways without any client code
--    running. The row's (user_id, kind, related_id) uniqueness keeps it
--    to exactly one notice per work.
--
-- 2. reengagement_sweep() finds signed-in readers (with a live device
--    token) who used to listen to music or take part in the forum but
--    have not done so in 14 days, and writes each of them one notice per
--    section per week — again flowing through the same bell + push path.
--    It is scheduled daily at 09:00 UTC when pg_cron is available; the
--    guarded block below leaves the function defined either way.

begin;

create or replace function public.notify_published()
returns trigger
language plpgsql
security definer
set search_path = public
as $notify$
declare
  v_user uuid;
  v_kind text;
  v_title text;
  v_body text;
  v_related text;
begin
  if tg_table_name = 'forum_discussions' then
    if new.status is distinct from 'Publish' then return new; end if;
    if tg_op = 'UPDATE' and old.status = 'Publish' then return new; end if;
    v_user := new.user_id;
    v_kind := 'forum_published';
    v_title := 'আপনার আলোচনা প্রকাশিত হয়েছে';
    v_body := coalesce(nullif(new.title, ''), '');
    v_related := new.id::text;
  elsif tg_table_name = 'music_tracks' then
    if new.status is distinct from 'Published' then return new; end if;
    if tg_op = 'UPDATE' and old.status = 'Published' then return new; end if;
    v_user := new.user_id;
    v_kind := 'music_published';
    v_title := 'আপনার গান প্রকাশিত হয়েছে';
    v_body := coalesce(nullif(new.title, ''), '');
    v_related := new.id::text;
  elsif tg_table_name = 'submitted_blogs' then
    if tg_op is distinct from 'UPDATE'
       or new.status is distinct from 'Approved'
       or old.status = 'Approved' then
      return new;
    end if;
    v_user := new.user_id;
    v_kind := 'article_published';
    v_title := 'আপনার প্রবন্ধ প্রকাশিত হয়েছে';
    v_body := coalesce(nullif(new.title, ''), '');
    v_related := coalesce(new.converted_blog_id::text, new.id::text);
  else
    return new;
  end if;

  if v_user is null then return new; end if;

  insert into public.user_notifications (user_id, kind, title, body, related_id)
  values (v_user, v_kind, v_title, v_body, v_related)
  on conflict (user_id, kind, related_id) do nothing;

  return new;
end;
$notify$;

drop trigger if exists forum_discussions_notify_published on public.forum_discussions;
create trigger forum_discussions_notify_published
  after insert or update of status on public.forum_discussions
  for each row execute function public.notify_published();

drop trigger if exists music_tracks_notify_published on public.music_tracks;
create trigger music_tracks_notify_published
  after insert or update of status on public.music_tracks
  for each row execute function public.notify_published();

drop trigger if exists submitted_blogs_notify_published on public.submitted_blogs;
create trigger submitted_blogs_notify_published
  after update of status on public.submitted_blogs
  for each row execute function public.notify_published();

-- The re-engagement audit: one nudge per stale section per reader per
-- week (the related_id carries the week's Monday, and the unique index
-- on user_notifications does the deduping). "Used to" means at least one
-- older love/post/reply; "stale" means nothing in the last 14 days.
create or replace function public.reengagement_sweep()
returns integer
language plpgsql
security definer
set search_path = public
as $sweep$
declare
  v_week text := to_char(date_trunc('week', timezone('utc', now())), 'YYYY-MM-DD');
  v_sent integer := 0;
  r record;
begin
  for r in
    select u.id as user_id,
      exists (select 1 from public.music_loves ml where ml.user_id = u.id)
        as music_ever,
      exists (select 1 from public.music_loves ml
              where ml.user_id = u.id
                and ml.created_at > now() - interval '14 days')
        as music_recent,
      exists (select 1 from public.forum_discussions d where d.user_id = u.id)
        as forum_disc_ever,
      exists (select 1 from public.forum_discussions d
              where d.user_id = u.id
                and d.created_at > now() - interval '14 days')
        as forum_disc_recent,
      exists (select 1 from public.forum_replies fr where fr.user_id = u.id)
        as forum_reply_ever,
      exists (select 1 from public.forum_replies fr
              where fr.user_id = u.id
                and fr.created_at > now() - interval '14 days')
        as forum_reply_recent
    from auth.users u
    where u.created_at < now() - interval '7 days'
      and exists (select 1 from public.device_tokens dt
                  where dt.user_id = u.id
                    and dt.updated_at > now() - interval '90 days')
  loop
    if r.music_ever and not r.music_recent then
      insert into public.user_notifications (user_id, kind, title, body, related_id)
      values (
        r.user_id,
        'reengage_music',
        'সঙ্গীতে ফিরে আসুন',
        'কিছুদিন সঙ্গীত শোনা হয়নি — নতুন প্রকাশিত গান অপেক্ষা করছে।',
        'music:' || v_week
      )
      on conflict (user_id, kind, related_id) do nothing;
      if found then v_sent := v_sent + 1; end if;
    end if;

    if (r.forum_disc_ever or r.forum_reply_ever)
       and not r.forum_disc_recent and not r.forum_reply_recent then
      insert into public.user_notifications (user_id, kind, title, body, related_id)
      values (
        r.user_id,
        'reengage_forum',
        'ফোরামে ফিরে আসুন',
        'কিছুদিন ফোরামে আসা হয়নি — আলোচনায় নতুন কিছু এসেছে।',
        'forum:' || v_week
      )
      on conflict (user_id, kind, related_id) do nothing;
      if found then v_sent := v_sent + 1; end if;
    end if;
  end loop;

  return v_sent;
end;
$sweep$;

-- Only the scheduler (postgres) may run the sweep; readers never call it.
revoke all on function public.reengagement_sweep() from public, anon, authenticated;

-- Daily at 09:00 UTC when pg_cron exists on this project. The guard keeps
-- the migration green on projects without the extension; the function is
-- defined either way and can be scheduled from the dashboard instead.
do $cron$
begin
  create extension if not exists pg_cron;
  begin
    perform cron.unschedule('reengagement_daily');
  exception when others then
    null;
  end;
  perform cron.schedule(
    'reengagement_daily',
    '0 9 * * *',
    'select public.reengagement_sweep()'
  );
exception when others then
  raise notice 'pg_cron unavailable: schedule public.reengagement_sweep() manually';
end
$cron$;

notify pgrst, 'reload schema';

commit;
