/**
 * vc75 batch guards: launcher shortcuts (Music/Games/Forum/Explore),
 * the announcement pipeline end to end (dashboard publish -> trigger ->
 * push-notify broadcast -> tray -> tap opens the popup), the auto-popup
 * switch, and the restyled startup modal.
 */
'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..', '..');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');
const KT = 'app/src/main/java/com/ningshingche/app';

test('the launcher icon offers Music, Games, Forum and Explore shortcuts', () => {
  const xml = read('app/src/main/res/xml/shortcuts.xml');
  for (const [id, route, labelKey] of [
    ['music', 'music', 'shortcut_music_title'],
    ['games', 'games', 'shortcut_games_title'],
    ['forum', 'forum', 'shortcut_forum_title'],
    ['explore', 'explore', 'shortcut_explore_title']
  ]) {
    assert.match(xml, new RegExp(`shortcutId="${id}"`), `${id} shortcut exists`);
    assert.match(xml, new RegExp(`android:name="nsc_route" android:value="${route}"`),
      `${id} shortcut carries the launch-route extra`);
    assert.match(xml, new RegExp(`@${'string'}/${labelKey}`), `${id} shortcut is labelled`);
    assert.ok(fs.existsSync(path.join(ROOT, `app/src/main/res/drawable/ic_shortcut_${id}.png`)),
      `${id} shortcut has its icon`);
  }
  assert.match(xml, /targetClass="com\.ningshingche\.app\.MainActivity"/, 'shortcuts open the app activity');

  const manifest = read('app/src/main/AndroidManifest.xml');
  assert.match(manifest, /android:name="android\.app\.shortcuts"/, 'the manifest registers the shortcuts');
  assert.match(manifest, /android:resource="@xml\/shortcuts"/, 'pointing at the shortcuts file');

  const launch = read(KT + '/notifications/LaunchRoute.kt');
  assert.match(launch, /ROUTE_GAMES -> return ReaderRoute\.Games/, 'the games shortcut lands on Games');
  assert.match(launch, /ROUTE_FORUM_HOME -> return ReaderRoute\.Forum/, 'the forum shortcut lands on Forum');
  assert.match(launch, /ROUTE_EXPLORE -> return ReaderRoute\.Explore/, 'the explore shortcut lands on Explore');
  assert.match(launch, /ROUTE_MUSIC -> return ReaderRoute\.Music/, 'the music shortcut lands on Music');

  const strings = read('app/src/main/res/values/strings.xml');
  assert.match(strings, /shortcut_music_title/, 'Bengali shortcut labels exist');
  const enStrings = read('app/src/main/res/values-en/strings.xml');
  assert.match(enStrings, /shortcut_music_title">Music/, 'English shortcut labels exist');
});

test('publishing an announcement pushes to every installed app', () => {
  const sql = read('backend/supabase/migrations/076_announcement_auto_push.sql');
  assert.match(sql, /'announcements'/, 'the permission key joins the allow-list');
  assert.match(sql, /add column if not exists auto_popup/, 'the auto-popup switch column exists');
  assert.match(sql, /add column if not exists push_on_publish/, 'the push switch column exists');
  assert.match(sql, /app_announcements_dashboard_read/, 'dashboard users can read drafts');
  assert.match(sql, /dashboard_has_permission\('announcements'\)/, 'writes are permission-gated');
  assert.match(sql, /function public\.notify_announcement_push\(\)/, 'the publish trigger function exists');
  assert.match(sql, /'ANNOUNCEMENT'/, 'the trigger posts the ANNOUNCEMENT type');
  assert.match(sql, /push-notify/, 'to the push edge function');
  assert.match(sql, /old\.is_active/, 're-publishing (inactive -> active) is what fires it');
  assert.match(sql, /push_on_publish/, 'and only when the row allows push');

  const edge = read('backend/supabase/functions/push-notify/index.ts');
  assert.match(edge, /payload\?\.type === "ANNOUNCEMENT"/, 'the edge function handles the broadcast');
  assert.match(edge, /restAllTokens\(\)/, 'it reads every device token');
  assert.match(edge, /kind: "announcement"/, 'the data message kind is announcement');
  assert.match(edge, /route: "announcement"/, 'taps route to the announcement');
  assert.match(edge, /announcement_kind/, 'the announcement kind rides along');
  assert.match(edge, /routeFor/, 'the one-to-one path still routes notifications');
});

test('the app posts announcement pushes and opens the popup on tap', () => {
  const service = read(KT + '/notifications/PushMessagingService.kt');
  assert.match(service, /record\.kind == "announcement"/, 'the push service branches announcements');
  assert.match(service, /NotificationKind\.ANNOUNCEMENT/, 'into their own tray kind');

  const manager = read(KT + '/notifications/AppNotificationManager.kt');
  assert.match(manager, /CHANNEL_ANNOUNCEMENTS/, 'announcements have their own channel');
  assert.match(manager, /ROUTE_ANNOUNCEMENT = "announcement"/, 'and their own launch route');
  assert.match(manager, /NotificationKind\.ANNOUNCEMENT -> ROUTE_ANNOUNCEMENT/, 'wired through the tray');

  const notice = read(KT + '/notifications/ContentNotice.kt');
  assert.match(notice, /ANNOUNCEMENT/, 'the kind enum carries it');

  const notifier = read(KT + '/notifications/ContentUpdateNotifier.kt');
  assert.match(notifier, /NotificationKind\.ANNOUNCEMENT -> prefs\.notificationSystem/,
    'the preference switch covers the new kind');

  const launch = read(KT + '/notifications/LaunchRoute.kt');
  assert.match(launch, /ROUTE_ANNOUNCEMENT/, 'taps resolve through LaunchRoute');
  assert.match(launch, /announcementPopup\(target\)/, 'to the popup signal');

  const navHost = read(KT + '/ui/reader/ReaderNavHost.kt');
  assert.match(navHost, /AnnouncementPopupPrefix/, 'the nav host recognises the popup signal');
  assert.match(navHost, /getLiveAnnouncement\(announcementId\)/, 'and fetches that announcement');
  assert.match(navHost, /startupAnnouncement = announcement/, 'popping it over the current screen');

  const client = read(KT + '/data/remote/SupabaseClient.kt');
  assert.match(client, /auto_popup=eq\.true/, 'the startup fetch honours the auto-popup switch');
  assert.match(client, /suspend fun getLiveAnnouncement\(id: String\)/, 'the by-id fetch exists');
  assert.match(client, /isLiveAt\(now\)/, 'both reads share the window rule');

  const models = read(KT + '/data/remote/SupabaseModels.kt');
  assert.match(models, /val autoPopup: Boolean = true/, 'the model carries the switch');
  assert.match(models, /optBoolean\("auto_popup", true\)/, 'read from the row');
});

test('the dashboard can set and publish announcements', () => {
  const page = read('backend/assets/js/announcements.js');
  assert.match(page, /NC\.views\.announcements/, 'the view registers');
  assert.match(page, /auto_popup/, 'the auto-popup switch is in the form');
  assert.match(page, /push_on_publish/, 'the push switch is in the form');
  assert.match(page, /mountImageUploader/, 'the image rides the media uploader');
  assert.match(page, /NC\.crud\.save\('announcements'/, 'saves go through the crud layer');
  assert.match(page, /Publish now/, 'publishing is one tap from the list');
  assert.match(page, /name="html"/, 'the advanced HTML field exists');

  const config = read('backend/assets/js/config.js');
  assert.match(config, /announcements: 'app_announcements'/, 'the config maps the table key');
  assert.match(config, /\{ id: 'announcements',/, 'the sidebar carries Announcements');
  assert.match(config, /announcements: '076_announcement_auto_push\.sql'/, 'the menu migration is named');

  const index = read('backend/index.html');
  assert.match(index, /assets\/js\/announcements\.js/, 'the page script loads');

  const setup = read('backend/setup.html');
  assert.match(setup, /'announcements', 'app_announcements'/, 'the setup check lists the table');
});

test('the startup modal is dressed up but keeps its contract', () => {
  const dialog = read(KT + '/ui/components/StartupAnnouncementDialog.kt');
  assert.match(dialog, /startup_announcement_modal/, 'the test tag stays');
  assert.match(dialog, /Icons\.Default\.Close/, 'every dressing has a close affordance');
  assert.match(dialog, /RoundedCornerShape\(28\.dp\)/, 'the card corners are rounder');
  assert.match(dialog, /RoundedCornerShape\(50\)/, 'the action button is a pill');
  assert.match(dialog, /Brush\.linearGradient/, 'the header keeps the gold gradient');
  assert.match(dialog, /loadDataWithBaseURL/, 'pushed HTML still renders as pushed');
  assert.match(dialog, /SocialEmbedPlayer/, 'embedded video still works');
  assert.match(dialog, /EditorialImage/, 'the plain image dressing still works');
});
