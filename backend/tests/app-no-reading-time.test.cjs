'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const app = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app');
const read = file => fs.readFileSync(path.join(app, file), 'utf8');
function kotlinFiles(dir) {
  return fs.readdirSync(dir, {withFileTypes: true}).flatMap(e =>
    e.isDirectory() ? kotlinFiles(path.join(dir, e.name)) : e.name.endsWith('.kt') ? [path.join(dir, e.name)] : []);
}

test('no reader-facing screen renders an article reading-time estimate', () => {
  for (const file of kotlinFiles(path.join(app, 'ui'))) {
    const text = fs.readFileSync(file, 'utf8');
    assert.doesNotMatch(text, /\breadingTimeMinutes\b|মিনিট পাঠ/, file);
  }
  const editorial = read('ui/editorial/EditorialComponents.kt');
  assert.match(editorial, /formatBengaliDate\(publishedDate\)/, 'byline keeps its date');
  assert.match(editorial, /if \(authorName\.isNotBlank\(\)\) add\(authorName\)/, 'and author');
  const article = read('ui/reader/ArticleScreen.kt');
  assert.match(article, /article\.summary\.viewsCount > 0/, 'article view counts remain');
  assert.doesNotMatch(article, /Icons\.Default\.Schedule/, 'no unused reading-time clock');
});

test('music timers and playback remain available', () => {
  const music = read('ui/components/MusicPlayer.kt');
  assert.match(music, /controller\.setSleepTimer\(minutes\)/);
  assert.match(music, /private fun formatMs\(ms: Long\)/);
});
