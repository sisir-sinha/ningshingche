'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const api = read(app + 'data/portal/PortalApi.kt');
const repo = read(app + 'data/portal/PortalRepository.kt');
const vm = read(app + 'ui/reader/ReaderViewModels.kt');
const music = read(app + 'ui/reader/MusicScreen.kt');
const list = read(app + 'ui/reader/ListScreens.kt');
const sql = read('backend/supabase/migrations/054_music_discovery.sql');

test('music and global search request paged song results from the API', () => {
  assert.match(api, /@POST\("rpc\/music_discovery"\)/);
  assert.match(repo, /SearchQuery\.music\(query/);
  assert.match(repo, /offset = offset\.coerceAtLeast\(0\)/);
  assert.match(vm, /fun searchMusic\(query: String/);
  assert.match(vm, /fun loadMoreMusicSearch\(\)/);
  const global = vm.slice(vm.indexOf('class SearchViewModel'));
  assert.doesNotMatch(global, /musicTracks\(limit = 500\)|filterSongs\(/);
  assert.match(global, /musicTrackPage\(0, forceNetwork = true, seed = seed, query = term\)/);
  assert.match(global, /fun loadMoreSongs\(\)/);
  assert.match(list, /onAction = if \(songsError != null/);
  assert.match(music, /val shownTracks = if \(searching\) search\.tracks else tracks/);
});

test('a refresh gets a new seed and later pages keep it and the snapshot', () => {
  assert.match(vm, /val seed = java\.util\.UUID\.randomUUID\(\)\.toString\(\)/);
  assert.match(vm, /musicSeed = seed/);
  assert.match(vm, /musicSnapshot = page\.rankingSnapshot/);
  assert.match(vm, /seed = musicSeed\.takeIf \{ musicRanked \}, snapshot = musicSnapshot/);
  assert.match(repo, /ranked\.exceptionOrNull\(\) !is PortalError\.SchemaMissing \|\| offset > 0/);
});

test('staged ranking prioritizes new tracks and protects raw listener data', () => {
  assert.match(sql, /language sql stable security invoker/);
  assert.match(sql, /interval '24 hours'/);
  assert.match(sql, /c\.views_count/);
  assert.match(sql, /c\.seconds/);
  assert.match(sql, /c\.love_count/);
  assert.doesNotMatch(sql, /viewer_key/);
  assert.match(sql, /md5\(r\.seed \|\| t\.id::text\)/);
});

test('ranking body has no Retrofit wildcard and a refresh failure does not block paging', () => {
  assert.match(api, /musicDiscovery\(@Body body: Map<String, @JvmSuppressWildcards Any>/);
  const refresh = vm.slice(vm.indexOf('fun refreshMusicPage()'), vm.indexOf('fun loadMoreMusic()'));
  assert.match(refresh, /_musicPageError\.value = if \(_musicPageTracks\.value\.isEmpty\(\)\)/);
  assert.match(refresh, /else null/);
  assert.ok(refresh.indexOf('musicSeed = seed') > refresh.indexOf('result.onSuccess'));
  const browse = read(app + 'ui/reader/MusicBrowseScreens.kt');
  assert.match(browse, /Button\(onClick = onRetryRefresh\)/);
  assert.match(browse, /Button\(onClick = onLoadMore\)/);
  assert.doesNotMatch(browse, /onRetryRefresh \?: onLoadMore/);
});
