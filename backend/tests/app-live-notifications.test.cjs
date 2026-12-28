// The live per-user notification system (migrations 060–062 + the app side):
// the server writes a row per update/comment/reply/edit/reaction on a
// reader's own discussion; the app polls the unread rows while it is in
// front, toasts each arrival at the top for five seconds of in-view time,
// deep-links to the exact row with a pulsing highlight, and lists the
// unseen ones behind the home bell that replaced Home's search button.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const APP = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'java', 'com', 'ningshingche', 'app');
const read = (rel) => fs.readFileSync(path.join(APP, rel), 'utf8');

const LIVE_UI = read('ui/components/LiveNotifications.kt');
const SEEN_STORE = read('notifications/LiveSeenStore.kt');
const LIVE_TEXT = read('notifications/LiveNoticeText.kt');
const HOME = read('ui/reader/HomeScreen.kt');
const HOST = read('ui/reader/ReaderNavHost.kt');
const DASH = read('ui/screens/UserDashboardScreen.kt');
const FORUM = read('ui/screens/ForumScreens.kt');
const ARTICLE = read('ui/reader/ArticleScreen.kt');
const MODELS = read('data/remote/InboxModels.kt');
const SUPA = read('data/remote/SupabaseClient.kt');
const NOTIFS = read('notifications/ContentUpdateNotifier.kt');
const MANAGER = read('notifications/AppNotificationManager.kt');
const LAUNCH = read('notifications/LaunchRoute.kt');
const PORTAL_MODELS = read('data/portal/PortalModels.kt');
const MIG = (n) => fs.readFileSync(path.join(__dirname, '..', 'supabase', 'migrations', `${n}.sql`), 'utf8');

test('the server writes one live row per event, to the owner only', () => {
  const sql = MIG('060_live_discussion_notifications');
  assert.match(sql, /notify_forum_reply_live/, 'a new answer or reply notifies');
  assert.match(sql, /notify_forum_reply_edited_live/, 'an edit notifies');
  assert.match(sql, /notify_forum_reaction_live/, 'a reaction notifies');
  assert.match(sql, /notify_article_comment_live/, 'an article comment notifies');
  assert.match(sql, /'forum_answer'/, 'a top-level answer names the discussion author kind');
  assert.match(sql, /'forum_reply_mine'/, 'a nested reply names the parent author');
  assert.match(sql, /'forum_edited'/, 'an edited answer/reply kind exists');
  assert.match(sql, /'forum_reaction'/, 'a reaction kind exists');
  assert.match(sql, /'article_comment'/, 'an article comment kind exists');
  assert.match(sql, /'article_comment_edited'/, 'an edited comment kind exists');
  assert.match(sql, /insert_live_notification/, 'one guarded helper writes them');
  assert.match(sql, /actor_id/, 'the actor travels with the row');
});

test('the article author is read through the submission that became the post (062)', () => {
  const sql = MIG('062_article_comment_author_via_submission');
  assert.match(sql, /converted_blog_id/, 'the submission link is the author path');
  assert.match(sql, /sb\.user_id/, 'the submission reader is the recipient');
  assert.ok(!/author_id/.test(sql.split('notify_article_comment_live')[1] || ''),
    'the editorial authors directory id is never treated as the reader');
});

test('the record carries the actor and the subject, and knows its kinds', () => {
  assert.match(MODELS, /val actorId/, 'actor id');
  assert.match(MODELS, /val actorName/, 'actor name');
  assert.match(MODELS, /val targetId/, 'target id');
  assert.match(MODELS, /val subjectId/, 'subject id');
  assert.match(MODELS, /KIND_FORUM_ANSWER = "forum_answer"/, 'forum answer const');
  assert.match(MODELS, /KIND_FORUM_REPLY_MINE = "forum_reply_mine"/, 'reply-to-mine const');
  assert.match(MODELS, /KIND_FORUM_EDITED = "forum_edited"/, 'edited const');
  assert.match(MODELS, /KIND_FORUM_REACTION = "forum_reaction"/, 'reaction const');
  assert.match(MODELS, /KIND_ARTICLE_COMMENT = "article_comment"/, 'article comment const');
  assert.match(MODELS, /KIND_ARTICLE_COMMENT_EDITED = "article_comment_edited"/, 'edited comment const');
  assert.match(MODELS, /val isLiveKind/, 'the is-live grouping exists');
  assert.match(MODELS, /val liveTargetId/, 'target derivation exists');
  assert.match(MODELS, /val liveSubjectId/, 'subject derivation exists');
});

test('the unread channel reads back, fail-open', () => {
  assert.match(SUPA, /fun getUnreadNotifications/, 'unread fetch exists');
  assert.match(SUPA, /is_read/, 'it asks only for unread rows');
  assert.match(NOTIFS, /isForumLive || it\.isArticleLive/, 'the tray ingest keeps live kinds');
  assert.match(MANAGER, /ROUTE_FORUM = "forum_discussion"/, 'a forum tray route exists');
  assert.match(MANAGER, /EXTRA_SUBJECT_ID/, 'the subject rides the tray intent');
  assert.match(LAUNCH, /comment:\$subject/, 'a tray comment opens at its comment');
  assert.match(LAUNCH, /forumThread\(target, subject\)/, 'a tray forum notice opens at its subject');
});

test('the toast is at the top, 90% wide, five in-view seconds, cross to dismiss', () => {
  assert.match(LIVE_UI, /fillMaxWidth\(0\.9f\)/, '90% of the width');
  assert.match(LIVE_UI, /padding\(top = 32\.dp\)/, 'placed 32dp from the top');
  assert.ok(!/inverseSurface/.test(LIVE_UI), 'no fixed inverse colours: the toast follows the user theme');
  assert.match(LIVE_UI, /colorScheme\.surface/, 'its ground is the theme surface (dark in dark theme)');
  assert.match(LIVE_UI, /testTag\("live_toast_see"\)/, 'a See button stands on the toast');
  assert.match(LIVE_UI, /tNow\("দেখুন"\)/, 'named in the reader language');
  assert.match(LIVE_UI, /TextButton\(\s*\n\s*onClick = onOpen,/, 'and it routes like a tap');
  assert.match(LIVE_UI, /LIVE_TOAST_MS = 5_000/, 'five seconds');
  assert.match(LIVE_UI, /resumedNow\.value/, 'the five seconds count only while in view');
  assert.match(LIVE_UI, /Icons\.Default\.Close/, 'a small cross dismisses');
  assert.match(LIVE_UI, /LIVE_TOAST_VISIBLE = 3/, 'several can show at once');
  assert.match(LIVE_UI, /LIVE_POLL_MS/, 'the channel polls while open');
  assert.match(LIVE_UI, /LIVE_BACKGROUND_MS/, 'and keeps reading, slower, while away');
  assert.match(LIVE_UI, /getUnreadNotifications|fetchUnread/, 'it reads the unread rows');
  assert.match(HOST, /LiveNotificationHost\(/, 'the host is mounted on every page');
});

test('seen and unseen are remembered on this device', () => {
  assert.match(SEEN_STORE, /PREFS_NAME = "nsc_live_seen"/, 'a device-local store');
  assert.match(SEEN_STORE, /fun seenIds\(/, 'it hands back the seen ids');
  assert.match(SEEN_STORE, /fun markSeen\(/, 'and records new ones');
  assert.match(SEEN_STORE, /fun isBaselined\(/, 'and whether the first baseline happened');
  assert.match(SEEN_STORE, /fun setBaselined\(/, 'persisted, so a reinstall starts clean');
  assert.match(LIVE_UI, /it\.id !in localSeen/, 'the bell only badges what this device has not seen');
  assert.match(LIVE_UI, /seenStore\.markSeen\(ids\)/, 'the first baseline is recorded as history');
  assert.match(LIVE_UI, /sessionBaselined/, 'a restart primes without re-toasting the waiting');
  assert.match(LIVE_UI, /fun declareSeen\(/, 'one declare-seen path for toast and bell alike');
  assert.match(LIVE_UI, /seenStore\.markSeen\(listOf\(id\)\)/, 'declaring persists on the device');
  assert.match(SEEN_STORE, /fun accountId\(/, 'the store knows whose memory it holds');
  assert.match(HOST, /LiveSeenStore\(app\)/, 'the host builds the store');
  assert.match(HOST, /uid == liveSeenStore\.accountId\(\)/, 'a returning account keeps its seen memory across restarts');
  assert.match(HOST, /notificationCenter\.declareSeen\(it\)/, 'opening a notice declares it seen');
});

test('a toast that spends its time, is crossed or is tapped becomes read', () => {
  assert.match(LIVE_UI, /onToastFinished/, 'finishing is one path');
  assert.match(LIVE_UI, /markRead\(/, 'and it marks read');
  assert.match(SUPA, /markNotificationRead/, 'the client write exists');
  assert.match(HOST, /markNotificationRead\(id\)/, 'the center marks through the client');
});

test('every notice jumps to the exact thing, by id, and lights it', () => {
  assert.match(HOST, /ReaderRoute\.forumThread\(record\.liveTargetId, record\.liveSubjectId\)/,
    'a forum notice opens the thread at its subject');
  assert.match(HOST, /ReaderRoute\.article\(record\.liveTargetId, "comment:\$\{record\.liveSubjectId\}"\)/,
    'an article notice opens at its comment');
  assert.match(FORUM, /highlightReplyId/, 'the thread accepts a subject to light');
  assert.match(FORUM, /scrollToReply/, 'the jump scrolls to the reply');
  assert.match(FORUM, /animateColorAsState/, 'the landing pulses');
  assert.match(ARTICLE, /highlightCommentId/, 'the article accepts a comment to light');
  assert.match(ARTICLE, /animateScrollToItem\(commentsIndex \+ at \+ 1\)/, 'the article scrolls to the comment');
  assert.match(HOST, /ForumThreadPattern/, 'the subject route exists');
});

test('the landing highlight bounces twice inside one second', () => {
  assert.match(FORUM, /FORUM_HIGHLIGHT_MS = 1_000L/, 'the forum light lasts one second');
  assert.match(FORUM, /answerPulse = true[\s\S]*?answerPulse = false[\s\S]*?answerPulse = true/,
    'the answer card bounces twice, finitely');
  assert.match(FORUM, /nestedPulse = true[\s\S]*?nestedPulse = false[\s\S]*?nestedPulse = true/,
    'so does the nested reply');
  assert.ok((ARTICLE.match(/delay\(1_000\)/g) || []).length >= 2,
    'the article light also lasts one second');
  assert.match(ARTICLE, /commentPulse = true[\s\S]*?commentPulse = false[\s\S]*?commentPulse = true/,
    'the comment card bounces twice, finitely');
  assert.ok(!/commentPulse = !commentPulse/.test(ARTICLE), 'no endless pulse remains');
  assert.ok(!/answerPulse = !answerPulse/.test(FORUM), 'nor in the forum cards');
});

test('edited answers, replies and comments say so', () => {
  assert.match(PORTAL_MODELS, /val editedAt/, 'forum rows carry the edit stamp');
  assert.match(PORTAL_MODELS, /val isEdited/, 'edited is derived');
  assert.match(FORUM, /edited = answer\.isEdited/, 'answers show the marker');
  assert.match(FORUM, /edited = reply\.isEdited/, 'replies show the marker');
  assert.match(ARTICLE, /comment\.isEdited/, 'comments show the marker');
  assert.match(FORUM, /t\("সম্পাদিত"\)/, 'the forum marker word');
  assert.match(ARTICLE, /tNow\("সম্পাদিত"\)/, 'the comment marker word');
});

test('Home lost its search button and gained the bell', () => {
  assert.ok(!/search_top_button/.test(HOME), 'no search button remains on Home');
  assert.ok(!/onSearchClick/.test(HOME), 'Home takes no search callback');
  assert.match(HOME, /testTag\("home_notifications_button"\)/, 'the bell is tagged');
  assert.match(HOME, /Icons\.Default\.Notifications/, 'the bell icon');
  assert.match(HOME, /DropdownMenu/, 'the small anchored list');
  assert.match(HOME, /tNow\("সব দেখুন"\)/, 'the see-all row');
  assert.match(HOME, /onNotificationsClick\(\)/, 'see-all goes to the dashboard notices');
  assert.match(HOST, /liveNotifications = notificationCenter\.unseen,/, 'the bell reads the center');
  assert.match(HOME, /BadgedBox/, 'the unseen count badges the bell');
});

test('the dashboard notices speak the live words and jump the same way', () => {
  assert.match(DASH, /liveNotificationText\(notice\)/, 'live rows use the localized sentence');
  assert.match(DASH, /onOpenForumThread\(notice\.liveTargetId, notice\.liveSubjectId\)/,
    'a forum notice opens at its subject');
  assert.match(DASH, /onOpenArticleComment\(notice\.liveTargetId, notice\.liveSubjectId\)/,
    'an article notice opens at its comment');
  assert.match(LIVE_TEXT, /tNow\("\{1\} আপনার আলোচনায় উত্তর দিয়েছেন"/, 'with-actor wording exists');
  assert.match(LIVE_TEXT, /tNow\("আপনার উত্তরে নতুন প্রতিক্রিয়া এসেছে"\)/, 'no-actor wording exists');
});

test('a reaction notice names the reaction itself (067)', () => {
  const sql = MIG('067_reaction_kind');
  assert.match(sql, /add column if not exists reaction_kind/, 'the column exists');
  assert.match(sql, /set reaction_kind = new\.kind/, 'the trigger stamps the reaction');
  assert.match(sql, /split_part\(related_id, ':', 4\)/, 'older rows backfill from related_id');
  assert.match(MODELS, /val reactionKind: String/, 'the record carries the reaction');
  assert.match(MODELS, /liveReactionKind/, 'the fallback reads related_id');
  assert.match(MODELS, /optString\("reaction_kind"/, 'REST parses the column');
  assert.match(LIVE_TEXT, /"like" -> tNow\("পছন্দ"\)/, 'like is named');
  assert.match(LIVE_TEXT, /"agree" -> tNow\("একমত"\)/, 'agree is named');
  assert.match(LIVE_TEXT, /"dislike" -> tNow\("অপছন্দ"\)/, 'dislike is named');
  assert.match(LIVE_TEXT, /\{2\} প্রতিক্রিয়া দিয়েছেন/, 'the toast and tray sentence names it');
});
