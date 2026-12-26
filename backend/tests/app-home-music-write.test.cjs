'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const EDITORIAL = read(app + 'ui/editorial/EditorialComponents.kt');
const PLAYER = read(app + 'ui/components/MusicPlayer.kt');
const HOME = read(app + 'ui/reader/HomeScreen.kt');
const HOST = read(app + 'ui/reader/ReaderNavHost.kt');

test('the home music rail shows the music placeholder, not the app logo', () => {
  assert.ok(!/EditorialImage\(\s*url = track\.thumbnailUrl/.test(EDITORIAL),
    'the generic logo-backed image is not what a song card draws');
  assert.match(EDITORIAL, /MusicThumbImage\(\s*url = track\.thumbnailUrl/,
    'song cards draw through the music thumbnail');
  assert.match(EDITORIAL, /placeholderSize = 48\.dp/,
    'with the small centred placeholder at rail-card size');
});

test('queue and floating-bar placeholders are small and centred', () => {
  assert.match(PLAYER, /placeholderSize: androidx\.compose\.ui\.unit\.Dp = 150\.dp/,
    'the big player cover keeps its large placeholder by default');
  assert.match(PLAYER, /MusicPlaceholderArt\(Modifier\.size\(placeholderSize\)\)/,
    'and every surface sizes its own');
  assert.match(PLAYER, /CoverArt\(url = track\.thumbnailUrl, modifier = Modifier\.size\(42\.dp\), corner = 8\.dp, placeholderSize = 22\.dp\)/,
    'the floating bar\'s 42dp thumb gets a 22dp placeholder');
  assert.match(PLAYER, /CoverArt\(url = item\.thumbnailUrl, modifier = Modifier\.size\(40\.dp\), corner = 8\.dp, placeholderSize = 20\.dp\)/,
    'the queue\'s 40dp thumb gets a 20dp one');
});

test('the writers rail has an All button to the writers page', () => {
  assert.match(EDITORIAL, /fun AuthorRail\(\s*authors: List<AuthorRef>,\s*onAuthorClick: \(AuthorRef\) -> Unit,\s*onSeeAll: \(\(\) -> Unit\)\? = null/,
    'the rail takes the see-all it never had');
  assert.match(EDITORIAL, /actionLabel = if \(onSeeAll != null\) t\("সব"\) else null/,
    'drawing the same All button as the music and video rails');
  assert.match(HOME, /onSeeAllAuthors: \(\(\) -> Unit\)\? = null/,
    'home carries the action down');
  assert.match(HOME, /AuthorRail\(\s*authors = feed\.authors,\s*onAuthorClick = onAuthorClick,\s*onSeeAll = onSeeAllAuthors/,
    'and hands it to the writers rail');
  assert.match(HOST, /onSeeAllAuthors = \{ navController\.navigate\(ReaderRoute\.AuthorsDirectory\) \}/,
    'forwarding to the writers directory page');
});
