'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
let PGlite;
try { ({ PGlite } = require('@electric-sql/pglite')); } catch (_) { /* optional local fixture */ }

test('ranked music SQL respects RLS, search, shuffle and paging', { skip: !PGlite }, async () => {
  const db = await PGlite.create();
  try {
    await db.exec(`
      create role anon nologin; create role authenticated nologin;
      create table public.music_tracks(id uuid primary key,title text,artist text,album text,genre text,description text,thumbnail_url text,audio_url text,file_provider text,file_storage_path text,duration_seconds integer,file_size_mb numeric,sort_order integer,created_at timestamptz,lyrics text,video_link text,user_id uuid,artist_image text,artist_description text,album_image text,album_description text,love_count integer,uploader_name text,views_count bigint,hidden boolean default false,imgbb_delete_url text);
      create table public.content_views(content_id uuid,content_type text,seconds_listened integer,viewer_key text);
      alter table public.music_tracks enable row level security;
      create policy public_music on public.music_tracks for select to anon,authenticated using (not hidden);
      grant select on public.music_tracks to anon,authenticated;
      insert into public.music_tracks(id,title,artist,audio_url,created_at,love_count,views_count,hidden,imgbb_delete_url)
      select ('00000000-0000-0000-0000-' || lpad(n::text,12,'0'))::uuid,
        case when n=4 then 'বাংলা গান' else 'Song '||n end, 'Singer', 'https://example.com/a.mp3',
        now() - case when n<=3 then interval '12 hours' else interval '2 days' end,
        case when n=4 then 1000 else 0 end, case when n=4 then 1000 else 0 end, n=35, 'secret'
      from generate_series(1,35) n;
      insert into public.content_views values ('00000000-0000-0000-0000-000000000004','music',60000,'private-identity');
    `);
    await db.exec(fs.readFileSync(path.join(__dirname, '../supabase/migrations/054_music_discovery.sql'), 'utf8'));
    await db.exec('set role anon');
    const query = async (sql, args = []) => (await db.query(sql, args)).rows;
    const first = await query("select * from public.music_discovery('seed-a',10,0,'',null)");
    assert.equal(first.length, 10);
    assert.ok(first.slice(0, 3).every(r => Number(r.id.slice(-2)) <= 3));
    assert.ok(first.every(r => !('imgbb_delete_url' in r) && !('viewer_key' in r)));
    const snapshot = first[0].ranking_snapshot;
    const second = await query("select * from public.music_discovery('seed-a',10,10,'',$1::timestamptz)", [snapshot]);
    assert.equal(second.length, 10);
    assert.equal(new Set([...first, ...second].map(r => r.id)).size, 20);
    const again = await query("select id from public.music_discovery('seed-a',10,0,'',$1::timestamptz)", [snapshot]);
    assert.deepEqual(again.map(r => r.id), first.map(r => r.id));
    const other = await query("select id from public.music_discovery('seed-b',10,0,'',$1::timestamptz)", [snapshot]);
    assert.notDeepEqual(other.map(r => r.id), first.map(r => r.id));
    const search = await query("select id from public.music_discovery('s',10,0,$1,$2::timestamptz)", ['বাংলা', snapshot]);
    assert.deepEqual(search.map(r => r.id), ['00000000-0000-0000-0000-000000000004']);
    const injection = await query("select id from public.music_discovery('s',10,0,$1,$2::timestamptz)", ["' ); drop table music_tracks; --", snapshot]);
    assert.equal(injection.length, 0);
    const last = await query("select id from public.music_discovery('s',10,30,'',$1::timestamptz)", [snapshot]);
    assert.ok(!last.some(r => r.id.endsWith('035')));
    await assert.rejects(db.query('select viewer_key from public.content_views'));
    let popular = 0;
    for (let n = 0; n < 100; n++) {
      const rows = await query("select id from public.music_discovery($1,10,3,'',$2::timestamptz)", ['x' + n, snapshot]);
      if (rows.some(r => r.id.endsWith('004'))) popular++;
    }
    assert.ok(popular > 60, `popular item appears often: ${popular}/100`);
  } finally { await db.close(); }
});
