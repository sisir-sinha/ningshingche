// The FCM client half: the messaging service that turns a push payload
// back into the app's own tray notices (same wording, channels, deep links
// and seen-stores as the poll path), the registrar that keeps the device
// token in step with the signed-in account, and the build wiring. The
// shipped google-services.json is a placeholder — the token fetch comes
// back blank until the owner's real Firebase file replaces it.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const read = (rel) => fs.readFileSync(path.join(__dirname, '..', '..', rel), 'utf8');
const SVC = read('app/src/main/java/com/ningshingche/app/notifications/PushMessagingService.kt');
const REG = read('app/src/main/java/com/ningshingche/app/notifications/PushRegistrar.kt');
const MANIFEST = read('app/src/main/AndroidManifest.xml');
const HOST = read('app/src/main/java/com/ningshingche/app/ui/reader/ReaderNavHost.kt');
const MAIN = read('app/src/main/java/com/ningshingche/app/MainActivity.kt');
const CLIENT = read('app/src/main/java/com/ningshingche/app/data/remote/SupabaseClient.kt');
const GRADLE = read('app/build.gradle.kts');
const TOML = read('gradle/libs.versions.toml');
const GS = JSON.parse(read('app/google-services.json'));

test('a push becomes the same tray notice the poll path posts', () => {
  assert.match(SVC, /FirebaseMessagingService/, 'extends the FCM service base');
  assert.match(SVC, /announceLive\(listOf\(record\)\)/, 'live kinds go through the shared tray path');
  assert.match(SVC, /LiveSeenStore\(this@PushMessagingService\)\.markSeen/, 'a shown push is declared seen on this device');
  assert.match(SVC, /appResumed/, 'foreground pushes leave the toast to the poll');
  assert.match(SVC, /ContentUpdatePolicy\.drafts/, 'older kinds post through the same draft policy');
  assert.match(SVC, /onNewToken/, 'rotated tokens re-register at once');
});

test('the manifest declares the messaging service for FCM events', () => {
  assert.match(MANIFEST, /\.notifications\.PushMessagingService/, 'the service is declared');
  assert.match(MANIFEST, /com\.google\.firebase\.MESSAGING_EVENT/, 'listening for FCM messages');
});

test('the device token follows the signed-in account', () => {
  assert.match(REG, /FirebaseMessaging\.getInstance\(\)\.token/, 'the current token is fetched');
  assert.match(REG, /task\.isSuccessful/, 'a failed token fetch must not be read through task.result (it throws)');
  assert.doesNotMatch(REG, /cont\.resume\(task\.result/, 'the unguarded task.result crash pattern is back');
  assert.match(HOST, /PushRegistrar\.registerCurrent/, 'sign-in registers the device');
  assert.match(HOST, /PushRegistrar\.unregisterStored/, 'sign-out removes the device');
  assert.match(CLIENT, /suspend fun registerDeviceToken/, 'registration is a client call');
  assert.match(CLIENT, /suspend fun unregisterDeviceToken/, 'removal is a client call');
  assert.match(CLIENT, /\/device_tokens/, 'against the 065 registry');
  assert.match(MAIN, /PushMessagingService\.appResumed = true/, 'the activity reports being on screen');
});

test('the build carries Firebase Messaging and awaits the real config', () => {
  assert.match(TOML, /firebase-messaging/, 'messaging is in the version catalog');
  assert.match(GRADLE, /libs\.firebase\.messaging/, 'the app module depends on it');
  assert.match(GRADLE, /libs\.plugins\.google\.services/, 'the google-services plugin is applied');
  const vc = Number(GRADLE.match(/versionCode = (\d+)/)[1]);
  assert.ok(vc >= 54, `versionCode ${vc} carries the FCM build`);
  assert.equal(
    GS.client[0].client_info.android_client_info.package_name,
    'com.ningshingche.app',
    'the placeholder config names this package',
  );
});
