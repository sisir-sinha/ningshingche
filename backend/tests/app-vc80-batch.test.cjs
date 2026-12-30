// vc80: the game audio is Ogg Vorbis now, not WAV. The seven music loops
// and eleven effects shipped as uncompressed PCM (~4.9 MB); the same sounds
// as Vorbis are ~0.36 MB. Resource names are unchanged (R.raw.game_music
// resolves to the .ogg), so no Kotlin moved. The tree takes code 80 because
// a 79 AAB may already have been built or uploaded.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..', '..');
const RAW = path.join(ROOT, 'app', 'src', 'main', 'res', 'raw');

test('no WAV ships; every game sound is Ogg', () => {
  const files = fs.readdirSync(RAW);
  assert.ok(files.length > 0, 'raw sounds exist');
  assert.deepEqual(files.filter((f) => f.endsWith('.wav')), [], 'no .wav left in res/raw');
  for (const name of ['game_music', 'game_music_word', 'game_music_puzzle', 'game_music_chess',
    'game_music_memory', 'game_music_numbers', 'game_music_quiz',
    'game_tap', 'game_select', 'game_flip', 'game_move', 'game_capture', 'game_check',
    'game_correct', 'game_wrong', 'game_intro', 'game_complete', 'game_lose']) {
    assert.ok(files.includes(`${name}.ogg`), `${name}.ogg exists`);
  }
});

test('the whole raw folder stays under a megabyte', () => {
  const total = fs.readdirSync(RAW).reduce((sum, f) => sum + fs.statSync(path.join(RAW, f)).size, 0);
  assert.ok(total < 1_000_000, `res/raw is ${total} bytes (was ~4.9 MB of WAV)`);
});

test('versionCode is 80', () => {
  const gradle = fs.readFileSync(path.join(ROOT, 'app', 'build.gradle.kts'), 'utf8');
  assert.match(gradle, /versionCode = 80/);
  assert.match(gradle, /versionName = "1\.3"/, 'still the 1.3 release');
});
