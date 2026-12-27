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

test('the comment card imports the intrinsicHeight it uses', () => {
  assert.match(ARTICLE, /import androidx\.compose\.foundation\.layout\.IntrinsicSize/,
    'the size enum');
  assert.match(ARTICLE, /import androidx\.compose\.foundation\.layout\.intrinsicHeight/,
    'and the modifier extension itself — importing the enum alone does not resolve it');
  assert.match(ARTICLE, /\.intrinsicHeight\(IntrinsicSize\.Max\)/,
    'the height variant, which is the one that exists');
});

test('the dashboard steps list is closed before it returns', () => {
  assert.match(DASHBOARD, /সবই এক জায়গায়।"\)\s*\)\s*\)\s*return steps/,
    'the last step closes, the list closes, then the return');
});
