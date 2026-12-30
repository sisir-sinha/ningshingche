'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../..');
const read = (p) => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';

// The owner's batch: publication notices, the account-menu swap, the home
// footer going, the animated drawer gamepad, the forum's hidden search,
// the remembered-pages back walk, icon follows with instant counters, the
// Undo toast on every database deed, the sign-in / notifications gate
// modal, and the re-engagement sweep (migration 072).

test('the account menu carries contributors instead of notifications and forum', () => {
  const account = read(app + 'ui/components/AccountHeaderButton.kt');
  assert.match(account, /testTag\("account_menu_contributors"\)/);
  assert.ok(!account.includes('account_menu_notifications'), 'the notifications link left the menu');
  assert.ok(!account.includes('account_menu_forum'), 'the forum link left the menu');
});

test('the home page has no footer any more', () => {
  const home = read(app + 'ui/reader/HomeScreen.kt');
  assert.ok(!home.includes('EditorialFooter('), 'no footer item in the home feed');
});

test('the drawer game row wears the animated gamepad, finitely', () => {
  const drawer = read(app + 'ui/components/PortalDrawer.kt');
  assert.match(drawer, /Icons\.Default\.SportsEsports/, 'a gamepad, not the trophy cup');
  assert.match(drawer, /gameIconPulse\.animateTo\(1\.3f/, 'one welcoming pulse when the drawer composes');
  assert.match(drawer, /animateIconOnPress = true/, 'and a spring while the row is pressed');
  assert.ok(!drawer.includes('rememberInfiniteTransition('), 'nothing loops in the drawer');
  assert.match(drawer, /Icons\.Default\.EmojiEvents/, 'the trophy still belongs to contributors');
});

test('the forum search hides until the magnifier opens it, like music', () => {
  const forum = read(app + 'ui/screens/ForumScreens.kt');
  assert.match(forum, /var searchVisible by remember \{ mutableStateOf\(false\) \}/, 'hidden at rest');
  assert.match(forum, /AnimatedVisibility\(\s*visible = searchVisible/, 'animated in and out');
  assert.match(forum, /searchVisible = !searchVisible/, 'the magnifier toggles it');
  assert.match(forum, /searchFocus\.requestFocus\(\)/, 'opening focuses the field');
});

test('back walks the remembered pages, then home, then double-press exits', () => {
  const history = read(app + 'ui/reader/VisitHistory.kt');
  assert.match(history, /private const val MAX = 3/, 'three pages at most');
  assert.match(history, /fun popPrevious\(/, 'the walk pops newest-first');
  assert.match(history, /getSharedPreferences/, 'kept on the device');
  const nav = read(app + 'ui/reader/ReaderNavHost.kt');
  assert.match(nav, /VisitHistory\.record\(context/, 'every landing is remembered');
  assert.match(nav, /VisitHistory\.popPrevious\(context/, 'back consults the memory');
  assert.match(nav, /DOUBLE_BACK_EXIT_WINDOW_MS/, 'and Home still exits on the second press');
});

test('follow is a small icon, inside the writer card, with its counter', () => {
  const follows = read(app + 'ui/components/Follows.kt');
  assert.match(follows, /Icons\.Default\.PersonAdd/, 'person-plus while unfollowed');
  assert.match(follows, /Icons\.Default\.PersonRemove/, 'person-minus while followed');
  assert.ok(!/OutlinedButton\(/.test(follows), 'no text pill any more');
  const editorial = read(app + 'ui/editorial/EditorialComponents.kt');
  assert.match(editorial, /testTag\("author_card_follow_button"\)/, 'the icon lives inside the card');
  assert.match(editorial, /followerCounts: Map<String, Int>/, 'and the card paints the counter');
  const client = read(app + 'data/remote/SupabaseClient.kt');
  assert.match(client, /suspend fun getFollowerCounts\(/, 'one batch read for the whole rail');
});

test('every database deed raises the shared Undo toast', () => {
  const follows = read(app + 'ui/components/Follows.kt');
  assert.match(follows, /AppToasts\.undo\(/, 'following and unfollowing');
  const vm = read(app + 'ui/reader/ReaderViewModels.kt');
  assert.match(vm, /AppToasts\.undo\(tNow\("মন্তব্য প্রকাশিত হয়েছে"\)\)/, 'posting a comment');
  assert.match(vm, /AppToasts\.undo\(tNow\("মন্তব্য সরানো হয়েছে"\)\)/, 'removing a comment');
  const forum = read(app + 'ui/screens/ForumScreens.kt');
  assert.match(forum, /AppToasts\.undo\(tNow\("উত্তর প্রকাশিত হয়েছে"\)\)/, 'posting a reply');
  assert.match(forum, /AppToasts\.undo\(tNow\("সম্পাদনা সংরক্ষণ হয়েছে"\)\)/, 'editing a reply');
  assert.match(forum, /AppToasts\.undo\(\s*when \(kind\)/, 'reacting');
});

test('a guest or a silent device gets the simultaneous gate modal', () => {
  const gate = read(app + 'ui/components/GatePrompt.kt');
  assert.match(gate, /object GatePrompts/, 'one door for every surface');
  assert.match(gate, /GateKind\.GUEST/, 'the sign-in door');
  assert.match(gate, /GateKind\.NOTIFICATIONS/, 'the notifications door');
  assert.match(gate, /ACTION_APP_NOTIFICATION_SETTINGS/, 'opened from the device itself');
  const nav = read(app + 'ui/reader/ReaderNavHost.kt');
  assert.match(nav, /GatePromptHost\(onLoginClick = \{ navController\.navigate\(ReaderRoute\.Login\) \}\)/,
    'hosted at the root');
  assert.match(nav, /if \(!isSignedIn\) GatePrompts\.guest\(\)/, 'follow asks through the gate');
  assert.match(nav, /AppNotificationManager\(context\)\.areNotificationsEnabled\(\)/,
    'and a signed-in reader with notifications off is asked once');
});

test('publication and the re-engagement sweep ride migration 072', () => {
  const sql = read('backend/supabase/migrations/072_published_notifications_reengagement.sql');
  assert.match(sql, /create trigger forum_discussions_notify_published/, 'discussions notify their author');
  assert.match(sql, /create trigger music_tracks_notify_published/, 'songs notify their uploader');
  assert.match(sql, /create trigger submitted_blogs_notify_published/, 'articles notify their writer');
  assert.match(sql, /'forum_published'/);
  assert.match(sql, /'music_published'/);
  assert.match(sql, /'article_published'/);
  assert.match(sql, /create or replace function public\.reengagement_sweep\(\)/, 'the audit exists');
  assert.match(sql, /'reengage_music'/, 'a weekly nudge per stale section');
  assert.match(sql, /'reengage_forum'/);
  assert.match(sql, /cron\.schedule\(\s*'reengagement_daily'/, 'scheduled daily where pg_cron lives');
  const kinds = read(app + 'data/remote/InboxModels.kt');
  assert.match(kinds, /KIND_REENGAGE_MUSIC/, 'and the app knows the nudge kinds');
  const text = read(app + 'notifications/LiveNoticeText.kt');
  assert.match(text, /KIND_FORUM_PUBLISHED ->/, 'with this device\'s own words for them');
});
