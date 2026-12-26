'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const BUTTON = read('app/src/main/java/com/ningshingche/app/ui/components/AccountHeaderButton.kt');

test('the top-bar profile image carries a circle border', () => {
  assert.match(BUTTON, /\.clip\(CircleShape\)\s*\.border\(1\.5\.dp, LocalEditorialTokens\.current\.accent, CircleShape\)/,
    'the ring sits on the circular clip, in the editorial accent');
  assert.match(BUTTON, /testTag\("header_profile_picture"\)[\s\S]{0,60}\)/,
    'on the header profile picture itself');
  assert.match(BUTTON, /import androidx\.compose\.foundation\.border/,
    'with the border modifier imported');
});
