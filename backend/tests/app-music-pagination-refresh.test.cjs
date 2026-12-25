'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app');
const read = name => fs.readFileSync(path.join(root, name), 'utf8');
const api = read('data/portal/PortalApi.kt');
const repo = read('data/portal/PortalRepository.kt');
const vm = read('ui/reader/ReaderViewModels.kt');
const screen = read('ui/reader/MusicScreen.kt');
const browse = read('ui/reader/MusicBrowseScreens.kt');
const forum = read('ui/screens/ForumScreens.kt');
const nav = read('ui/reader/ReaderNavHost.kt');

test('music first and subsequent pages are ten raw rows with stable ordering and forced network', () => {
  assert.match(api, /sort_order\.asc,created_at\.desc,id\.asc/);
  assert.match(repo, /const val MUSIC_PAGE_SIZE = 10/);
  assert.match(repo, /api\.musicTracks\(select = select, limit = MUSIC_PAGE_SIZE,[\s\S]*?offset = offset\.coerceAtLeast\(0\),[\s\S]*?if \(forceNetwork\) "no-cache"/);
  assert.match(repo, /rows\.map \{ it\.toItem\(\) \}\.filter \{ it\.hasPlayableSource\(\) \},\s*rows\.size/);
  assert.match(vm, /musicOffset = offset \+ page\.rawCount/);
  assert.match(vm, /page\.rawCount == MUSIC_PAGE_SIZE/);
});

test('refresh invalidates in-flight pagination and errors preserve the prior list', () => {
  assert.match(vm, /val generation = \+\+musicPageGeneration/);
  assert.match(vm, /musicPageJob\?\.cancel\(\)/);
  assert.match(vm, /if \(musicPageGeneration != generation\) return@launch/);
  assert.match(vm, /if \(_musicPageLoading\.value \|\| _musicPageMoreLoading\.value \|\| !_musicPageHasMore\.value\) return/);
  assert.match(screen, /LaunchedEffect\(Unit\) \{ viewModel\.refreshMusicPage\(\) \}/);
  assert.match(screen, /onRetryRefresh = if \(!searching && refreshFailed\) viewModel::refreshMusicPage/);
  assert.match(browse, /listState\.isScrollInProgress/);
  assert.match(browse, /pageError != null/);
});

test('forum reloads search and bypasses cached categories while preserving editor drafts', () => {
  assert.match(forum, /LaunchedEffect\(query, reloadToken\)/);
  assert.match(forum, /if \(onRefreshClick != null\) \{\s*PullToRefreshBox/);
  assert.match(nav, /refreshCategory = \{ room -> app\.portalRepository\.forumCategory\(room, forceRefresh = true\) \}/);
});
