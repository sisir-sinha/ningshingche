'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const dir = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app/playback');
const read = f => fs.readFileSync(path.join(dir, f), 'utf8');
const service = read('MusicPlaybackService.kt');
const coordinator = read('MusicResumeCoordinator.kt');
const positions = read('MusicResumePositions.kt');

test('bookmarks are owned by the media service and stay local', () => {
  assert.match(service, /MusicResumeCoordinator\(this, player\)/);
  assert.match(service, /resumeCoordinator\?\.release\(\)/);
  assert.match(coordinator, /getSharedPreferences\("music_resume_positions_v1", Context\.MODE_PRIVATE\)/);
  assert.match(coordinator, /CHECKPOINT_INTERVAL_MS = 5_000L/);
  assert.doesNotMatch(coordinator, /Supabase|http|https|Request\.Builder/);
});

test('switch, pause, seek, completion and service shutdown are accounted for', () => {
  assert.match(coordinator, /onPositionDiscontinuity\(oldPosition: Player\.PositionInfo/);
  assert.match(coordinator, /DISCONTINUITY_REASON_AUTO_TRANSITION/);
  assert.match(coordinator, /DISCONTINUITY_REASON_SEEK/);
  assert.match(coordinator, /positions\.transition\(id\)/);
  assert.match(coordinator, /if \(!explicitlySeeked\) player\.seekTo\(saved\)/);
  assert.match(coordinator, /onIsPlayingChanged/);
  assert.match(coordinator, /onPlayerError/);
  assert.match(coordinator, /handler\.removeCallbacks\(ticker\)/);
  assert.match(positions, /if \(ended\) 0L/);
});
