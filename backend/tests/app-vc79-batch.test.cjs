// v1.3 release pin: Play's last published build is versionCode 40 (v1.1,
// Submission 3, published 2026-12-31). The repo's local sequence ran ahead
// (78), and 78's first AAB never compiled; 79 was prepared next but a
// size-optimised build followed before any upload was confirmed, so it
// takes code 80 — above the published 40 and every possibly-burned code
// below it, which Play accepts unconditionally. Next bump is 81.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const GRADLE = fs.readFileSync(path.join(__dirname, '..', '..', 'app', 'build.gradle.kts'), 'utf8');

test('the 1.3 release is versionCode 80 / versionName 1.3', () => {
  assert.match(GRADLE, /versionCode = 80/, 'above the published 40 and every possibly-burned code below it');
  assert.match(GRADLE, /versionName = "1\.3"/, 'the name users and the listing see');
});
