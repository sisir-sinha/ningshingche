// v1.3 release pin: Play's last published build is versionCode 40 (v1.1,
// Submission 3, published 2026-12-31). The repo's local sequence ran ahead
// (78), and 78's first AAB never compiled — so the 1.3 release takes code
// 79: above both the published 40 and the possibly-burned 78, which Play
// accepts unconditionally. Next bump is 80.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const GRADLE = fs.readFileSync(path.join(__dirname, '..', '..', 'app', 'build.gradle.kts'), 'utf8');

test('the 1.3 release is versionCode 79 / versionName 1.3', () => {
  assert.match(GRADLE, /versionCode = 79/, 'above the published 40 and the burned 78');
  assert.match(GRADLE, /versionName = "1\.3"/, 'the name users and the listing see');
});
