'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const PLAYER = read(app + 'ui/components/MusicPlayer.kt');
const ARTICLE = read(app + 'ui/reader/ArticleScreen.kt');
const DASHBOARD = read(app + 'ui/screens/UserDashboardScreen.kt');

test('the player icon rows separate their named arguments', () => {
  for (const [label, anchor] of [['পছন্দ', 'like'], ['ডাউনলোড', 'download'], ['লিরিক', 'lyrics']]) {
    assert.match(PLAYER, new RegExp(`label = t\\("${label}"\\),\\s*modifier = Modifier\\.tutorialAnchor\\("${anchor}", tutorialTargets\\)`),
      `the ${anchor} icon carries its comma`);
  }
  assert.match(PLAYER, /import androidx\.compose\.material3\.Button/,
    'the tutorial finish button is imported');
});

test('the comment card strip needs no intrinsic-size modifiers', () => {
  assert.ok(!ARTICLE.includes('intrinsicSize') && !ARTICLE.includes('intrinsicHeight'),
    'neither variant exists in this Compose version — both failed to resolve');
  assert.match(ARTICLE, /\.drawBehind \{/,
    'the accent strip is drawn at the height of the row itself');
  assert.match(ARTICLE, /size = Size\(4\.dp\.toPx\(\), size\.height\)/,
    'spanning exactly the card, however tall the actions below make it');
});

test('the dashboard steps list is closed before it returns', () => {
  assert.match(DASHBOARD, /সবই এক জায়গায়।"\)\s*\)\s*\)\s*return steps/,
    'the last step closes, the list closes, then the return');
});
