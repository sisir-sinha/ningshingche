'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const uiRoot = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app/ui');
const readUi = file => fs.readFileSync(path.join(uiRoot, file), 'utf8');
const readRoot = file => fs.readFileSync(path.join(__dirname, '../..', file), 'utf8');

const migration = readRoot('backend/supabase/migrations/055_app_announcements.sql');
const models = readRoot('app/src/main/java/com/ningshingche/app/data/remote/SupabaseModels.kt');
const client = readRoot('app/src/main/java/com/ningshingche/app/data/remote/SupabaseClient.kt');
const dialog = readUi('components/StartupAnnouncementDialog.kt');
const host = readUi('reader/ReaderNavHost.kt');

test('migration 055 creates the dashboard-controlled announcements table with gated reads and writes', () => {
  assert.match(migration, /create table public\.app_announcements/);
  assert.match(migration, /kind in \('festival', 'notice', 'greeting', 'custom'\)/);
  assert.match(migration, /alter table public\.app_announcements enable row level security/);
  assert.match(migration, /app_announcements_public_read/);
  assert.match(migration, /for select\s+to anon, authenticated\s+using \(\s+is_active\s+and \(starts_at is null or starts_at <= now\(\)\)\s+and \(ends_at is null or ends_at >= now\(\)\)/);
  assert.match(migration, /dashboard_has_permission\('announcements'\)/);
  assert.match(migration, /app_announcements_touch_updated_at/);
});

test('app model and client fetch the highest-priority live announcement', () => {
  assert.match(models, /data class StartupAnnouncement\(/);
  assert.match(models, /actionLabel = json\.optString\("action_label", ""\)/);
  assert.match(models, /updatedAt = json\.optString\("updated_at", ""\)/);
  assert.match(client, /suspend fun getStartupAnnouncement\(\)/);
  assert.match(client, /\/app_announcements\?select=\*&is_active=eq\.true&auto_popup=eq\.true&order=priority\.desc,created_at\.desc&limit=5/);
  assert.match(client, /runCatching \{ java\.time\.Instant\.parse\(it\) \}/);
});

test('startup modal dresses the announcement and its optional action', () => {
  assert.match(dialog, /fun StartupAnnouncementModal\(/);
  assert.ok(dialog.includes('testTag("startup_announcement_modal")'));
  assert.match(dialog, /"festival" -> "🎉"/);
  assert.match(dialog, /"notice" -> "📢"/);
  assert.match(dialog, /announcement\.imageUrl\.isNotBlank\(\)/);
  assert.match(dialog, /onAction\(announcement\.actionUrl\)/);
  assert.match(dialog, /fontSize = textSize\(/);
  assert.doesNotMatch(dialog, /\d+\.?\d*\.sp\b/);
});

test('reader app checks once per launch, after first-run, and shows once a day', () => {
  assert.match(host, /app\.supabaseClient\.getStartupAnnouncement\(\)/);
  assert.match(host, /currentRoute == ReaderRoute\.Splash \|\| currentRoute == ReaderRoute\.FirstRun/);
  assert.match(host, /"\$\{java\.time\.LocalDate\.now\(\)\}\|\$\{announcement\.id\}\|\$\{announcement\.updatedAt\}"/);
  assert.match(host, /getSharedPreferences\("startup_announcements", Context\.MODE_PRIVATE\)/);
  assert.match(host, /StartupAnnouncementModal\(/);
});

test('pushed html renders as-is in a scrollable WebView, never translated', () => {
  assert.match(migration, /html text not null default '' check \(char_length\(html\) <= 200000\)/);
  assert.match(models, /html = json\.optString\("html", ""\)/);
  assert.match(dialog, /announcement\.html/);
  assert.match(dialog, /WebView\(context\)/);
  assert.match(dialog, /settings\.javaScriptEnabled = true/);
  assert.match(dialog, /loadDataWithBaseURL\(/);
  assert.match(dialog, /heightIn\(max = 520\.dp\)/);
  assert.match(dialog, /verticalScroll\(rememberScrollState\(\)\)/);
});

test('announcement can be an image or an iframe video, not only html', () => {
  assert.match(migration, /video_url text not null default '' check \(char_length\(video_url\) <= 2048\)/);
  assert.match(models, /videoUrl = json\.optString\("video_url", ""\)/);
  assert.match(dialog, /import com\.ningshingche\.app\.ui\.editorial\.SocialEmbedPlayer/);
  assert.match(dialog, /announcement\.videoUrl\.isNotBlank\(\)/);
  assert.match(dialog, /SocialEmbedPlayer\(/);
  assert.match(dialog, /url = announcement\.videoUrl/);
  assert.match(dialog, /settings\.mediaPlaybackRequiresUserGesture = false/);
});
