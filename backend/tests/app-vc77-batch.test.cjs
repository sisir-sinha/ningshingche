// vc77: being followed is a notification, and the dashboard count opens
// the follower list — migration 077 (new_follower trigger + my_followers
// RPC), the app kind/routing, and the dashboard modal.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const APP = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'java', 'com', 'ningshingche', 'app');
const read = (rel) => fs.readFileSync(path.join(APP, rel), 'utf8');

const M77 = fs.readFileSync(path.join(__dirname, '..', 'supabase', 'migrations', '077_follow_notification_and_followers.sql'), 'utf8');
const MODELS = read('data/remote/InboxModels.kt');
const FOLLOW_MODELS = read('data/remote/FollowModels.kt');
const LIVE_TEXT = read('notifications/LiveNoticeText.kt');
const NOTIFIER = read('notifications/ContentUpdateNotifier.kt');
const LIVE_UI = read('ui/components/LiveNotifications.kt');
const HOST = read('ui/reader/ReaderNavHost.kt');
const DASH = read('ui/screens/UserDashboardScreen.kt');
const CLIENT = read('data/remote/SupabaseClient.kt');
const VM = read('ui/viewmodel/ReaderWorkspaceViewModel.kt');

test('077 notifies a followed reader through the live channel', () => {
  assert.match(M77, /target_type is distinct from 'user'/, 'author follows stay silent');
  assert.match(M77, /insert_live_notification\(\s*new\.target_id,\s*new\.follower_id,\s*'new_follower'/, 'one live notice to the followed reader');
  assert.match(M77, /new\.follower_id::text,\s*new\.follower_id::text/, 'related and target both point at the follower');
  assert.match(M77, /after insert on public\.user_follows/, 'trigger rides the follow insert');
});

test('077 my_followers answers only the caller', () => {
  assert.match(M77, /f\.target_id = auth\.uid\(\)/, 'scoped to the signed-in reader');
  assert.match(M77, /grant execute on function public\.my_followers\(\) to authenticated/);
  assert.match(M77, /revoke all on function public\.my_followers\(\) from public/);
});

test('the new_follower kind is a first-class live kind in the app', () => {
  assert.match(MODELS, /KIND_NEW_FOLLOWER = "new_follower"/);
  assert.match(MODELS, /val isNewFollower: Boolean/, 'model exposes the kind');
  assert.match(MODELS, /isLiveKind: Boolean[\s\S]*?isNewFollower/, 'live kinds include it (toast on arrival)');
  assert.match(LIVE_TEXT, /KIND_NEW_FOLLOWER ->/, 'device-side sentence');
  assert.match(LIVE_TEXT, /\{1\} আপনাকে অনুসরণ করতে শুরু করেছেন/, 'names the follower');
  assert.match(NOTIFIER, /isNewFollower/, 'tray notice path includes it');
  assert.match(LIVE_UI, /isNewFollower/, 'in-app toast path includes it');
});

test('the notice opens the follower page from every surface', () => {
  assert.match(HOST, /record\.isNewFollower ->\s*navController\.navigate\(ReaderRoute\.publicProfile\(record\.liveTargetId\)\)/);
  assert.match(DASH, /notice\.isNewFollower && notice\.liveTargetId\.isNotBlank\(\)/);
  assert.match(DASH, /onOpenUserProfile\(notice\.liveTargetId\)/);
  assert.equal((HOST.match(/onOpenUserProfile = \{ id -> navController\.navigate\(ReaderRoute\.publicProfile\(id\)\) \}/g) || []).length, 2,
    'both dashboard mounts wire the follower tap-through');
});

test('the dashboard count opens the follower list modal', () => {
  assert.match(DASH, /testTag\("dashboard_followers"\)\s*\.clickable \{ onFollowersClick\(\) \}/, 'the count text is tappable');
  assert.match(DASH, /testTag\("follower_list_modal"\)/, 'modal tagged');
  assert.match(DASH, /testTag\("follower_row"\)/, 'rows tagged');
  assert.match(DASH, /FollowerListDialog\(/, 'dialog composed from the screen state');
  assert.match(CLIENT, /rpc\/my_followers/, 'client calls the RPC');
  assert.match(CLIENT, /fun getMyFollowers\(\)/);
  assert.match(FOLLOW_MODELS, /data class FollowerRecord/);
  assert.match(VM, /suspend fun myFollowersList\(\)/, 'view model exposes the list');
});

test('versionCode is 80', () => {
  const gradle = fs.readFileSync(path.join(__dirname, '..', '..', 'app', 'build.gradle.kts'), 'utf8');
  assert.match(gradle, /versionCode = 80/);
});
