'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app');
const read = name => fs.readFileSync(path.join(root, name), 'utf8');
const video = read('ui/editorial/VideoPlayer.kt');
const host = read('ui/editorial/FullscreenVideoHost.kt');
const music = read('ui/components/MusicPlayer.kt');
const controller = read('playback/MusicController.kt');

test('embedded video supports native custom fullscreen and exits safely', () => {
  assert.match(video, /override fun onShowCustomView\(view: View\?, callback: WebChromeClient\.CustomViewCallback\?\)/);
  assert.match(video, /fullscreen\.show\(view, callback\)/);
  assert.match(video, /override fun onHideCustomView\(\) \{ fullscreen\.hide\(\) \}/);
  assert.match(video, /onDismissRequest = fullscreen::hide/);
  assert.match(video, /fullscreen\.hide\(\)[\s\S]*?view\.destroy\(\)/);
  assert.match(host, /removeView\(current\)/);
  assert.match(host, /previous\?\.onCustomViewHidden\(\)/);
});

test('screen timeout, retries, and ordinary recompositions are handled separately', () => {
  assert.match(video, /keepScreenOn = true/);
  assert.match(video, /view\.keepScreenOn = false/);
  assert.match(video, /val request = html to retryKey/);
  assert.match(video, /if \(view\.tag != request\)/);
  assert.match(video, /Lifecycle\.Event\.ON_PAUSE -> webView\?\.onPause\(\)/);
  assert.match(video, /Lifecycle\.Event\.ON_RESUME -> webView\?\.onResume\(\)/);
  assert.match(music, /retryKey = videoRetry/);
  assert.match(music, /videoRetry \+= 1/);
});

test('music does not intercept video seeking or obscure the fullscreen button', () => {
  assert.match(music, /if \(showQueue \|\| state\.showVideo\) return@pointerInput/);
  assert.match(music, /align\(if \(showVideo\) Alignment\.TopEnd else Alignment\.BottomEnd\)/);
  assert.match(controller, /if \(_state\.value\.showVideo\) hideVideo\(resumeAudio = true\)/);
});
