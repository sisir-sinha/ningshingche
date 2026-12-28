// The follow system (migrations 063–064 + the app side): a reader follows
// another reader or an editorial author; a newly published article tells
// every follower at once through the live channel. Follow buttons sit on
// the contributors board, the home writers rail, the writer page and the
// profile page (where the lone flag icon became Follow + Report), and every
// live arrival also becomes an Android tray notice immediately.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const APP = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'java', 'com', 'ningshingche', 'app');
const read = (rel) => fs.readFileSync(path.join(APP, rel), 'utf8');
const MIG = (n) => fs.readFileSync(path.join(__dirname, '..', 'supabase', 'migrations', `${n}.sql`), 'utf8');

const M63 = MIG('063_follow_system');
const M64 = MIG('064_follow_notify_on_conversion');
const CLIENT = read('data/remote/SupabaseClient.kt');
const FOLLOW_MODEL = read('data/remote/FollowModels.kt');
const FOLLOWS_UI = read('ui/components/Follows.kt');
const LIVE_UI = read('ui/components/LiveNotifications.kt');
const NOTIFIER = read('notifications/ContentUpdateNotifier.kt');
const LIVE_TEXT = read('notifications/LiveNoticeText.kt');
const MODELS = read('data/remote/InboxModels.kt');
const HOST = read('ui/reader/ReaderNavHost.kt');
const HOME = read('ui/reader/HomeScreen.kt');
const RAIL = read('ui/editorial/EditorialComponents.kt');
const BOARD = read('ui/screens/ContributorScreen.kt');
const AUTHOR = read('ui/reader/ListScreens.kt');
const PROFILE = read('ui/screens/PublicProfileScreen.kt');
const DASH = read('ui/screens/UserDashboardScreen.kt');

test('the follow table is the reader\'s own, guarded by row-level rules', () => {
  assert.match(M63, /create table if not exists public\.user_follows/, 'the table exists');
  assert.match(M63, /target_type in \('user', 'author'\)/, 'both target kinds');
  assert.match(M63, /primary key \(follower_id, target_type, target_id\)/, 'one row per pair');
  assert.match(M63, /enable row level security/, 'RLS is on');
  assert.match(M63, /for select\s+to authenticated\s+using \(true\)/, 'signed-in readers can read follow state');
  assert.match(M63, /for insert[\s\S]*?follower_id = auth\.uid\(\)/, 'a reader writes only their own follows');
  assert.match(M63, /for delete[\s\S]*?follower_id = auth\.uid\(\)/, 'and removes only their own');
});

test('a newly published article tells the followers of both author doors, once', () => {
  assert.match(M63, /notify_followers_new_article/, 'the publish trigger function exists');
  assert.match(M63, /after insert or update of status on public\.blogs/, 'it watches the publish moment');
  assert.match(M63, /new\.status is distinct from 'Publish'/, 'drafts are silent');
  assert.match(M63, /old\.status = 'Publish'/, 'a re-edit of a live article does not re-tell');
  assert.match(M63, /target_type = 'author' and f\.target_id = new\.author_id/, 'editorial-author followers');
  assert.match(M63, /target_type = 'user' and actor is not null and f\.target_id = actor/, 'submitter followers');
  assert.match(M63, /converted_blog_id/, 'the submission door is the converted link');
  assert.match(M63, /'followed_article'/, 'one kind for both doors');
  assert.match(M63, /insert_live_notification\(/, 'the guarded writer is reused (dedupe, blocks, switch)');
  assert.match(M64, /after insert or update of converted_blog_id on public\.submitted_blogs/,
    'the late-link door fires when the submission is tied to its blog');
  assert.match(M64, /bstatus is distinct from 'Publish'/, 'and only once the blog is live');
});

test('the client reads and flips follows, fail-open', () => {
  assert.match(FOLLOW_MODEL, /TYPE_USER = "user"/, 'user type const');
  assert.match(FOLLOW_MODEL, /TYPE_AUTHOR = "author"/, 'author type const');
  assert.match(CLIENT, /fun getMyFollows/, 'my follows fetch exists');
  assert.match(CLIENT, /user_follows\?select=target_type,target_id/, 'it reads the pair');
  assert.match(CLIENT, /fun followTarget/, 'follow write exists');
  assert.match(CLIENT, /resolution=ignore-duplicates/, 'double-taps are harmless');
  assert.match(CLIENT, /fun unfollowTarget/, 'unfollow write exists');
  assert.match(FOLLOWS_UI, /class FollowController/, 'one holder for every surface');
  assert.match(FOLLOWS_UI, /fun toggleUser/, 'user toggle');
  assert.match(FOLLOWS_UI, /fun toggleAuthor/, 'author toggle');
  assert.match(FOLLOWS_UI, /tNow\("অনুসরণ করুন"\)/, 'the follow word');
  assert.match(FOLLOWS_UI, /tNow\("অনুসরণ করছেন"\)/, 'the following word');
  assert.match(HOST, /FollowController\(/, 'the host owns it');
  assert.match(HOST, /followController\.setAccount\(uid\)/, 'and resets it with the account');
});

test('every arrival becomes an Android tray notice at once', () => {
  assert.match(LIVE_UI, /announceTray/, 'the center announces to the tray');
  assert.match(LIVE_UI, /isFollowedArticle/, 'followed-article arrivals toast too');
  assert.match(LIVE_UI, /LIVE_BACKGROUND_MS/, 'background reads keep the tray prompt');
  assert.match(NOTIFIER, /fun announceLive/, 'the notifier posts arrivals immediately');
  assert.match(NOTIFIER, /liveNotices\(records\)/, 'one shared live mapper');
  assert.match(NOTIFIER, /NotificationKind\.ARTICLE/, 'a followed article routes as an article');
  assert.match(HOST, /announceLive\(records\)/, 'the host wires the announce');
  assert.match(MODELS, /KIND_FOLLOWED_ARTICLE = "followed_article"/, 'the kind const');
  assert.match(MODELS, /val isFollowedArticle/, 'the kind grouping');
  assert.match(LIVE_TEXT, /KIND_FOLLOWED_ARTICLE/, 'its words exist');
  assert.match(LIVE_TEXT, /tNow\("\{1\} একটি নতুন প্রবন্ধ প্রকাশ করেছেন"/, 'with the writer named');
  assert.match(HOST, /record\.isFollowedArticle/, 'tapping it opens the article');
});

test('follow buttons stand where readers meet people', () => {
  // Contributors board + home mini list.
  assert.match(BOARD, /onToggleUserFollow/, 'the board takes the toggle');
  assert.match(BOARD, /FollowButton\(/, 'and draws the button');
  assert.match(BOARD, /row\.userId != currentUserId/, 'never on your own card');
  assert.match(HOME, /followingUserIds/, 'home carries the user follows too');
  // Home writers rail.
  assert.match(RAIL, /fun AuthorRail\(/, 'the rail');
  assert.match(RAIL, /FollowButton\(/, 'a pill under each writer');
  assert.match(HOME, /followingAuthorIds = followingAuthorIds/, 'home feeds the rail');
  // Writer page.
  assert.match(AUTHOR, /onToggleFollow/, 'the writer page takes the toggle');
  assert.match(AUTHOR, /testTag\("author_follow_button"\)/, 'and says so');
  // Profile page: Follow + labelled Report, no lone flag in the top bar.
  assert.ok(!/IconButton\(onClick = \{ showReport = true \}\)/.test(PROFILE),
    'the lone flag icon is gone from the top bar');
  assert.match(PROFILE, /testTag\("public_profile_follow"\)/, 'the follow button');
  assert.match(PROFILE, /testTag\("public_profile_report"\)/, 'the labelled report button');
  assert.match(PROFILE, /tNow\("রিপোর্ট"\)/, 'report is a word now, not only a flag');
  assert.match(PROFILE, /onReport = if \(reportUser != null\)/, 'report keeps its gate');
});

test('the dashboard speaks and opens followed-article notices', () => {
  assert.match(DASH, /notice\.isFollowedArticle/, 'the card knows the kind');
  assert.match(DASH, /onOpenArticleById\(notice\.liveTargetId\)/, 'and opens the article');
  assert.match(HOST, /onOpenArticleById = \{ id -> navController\.navigate\(ReaderRoute\.article\(id\)\) \}/,
    'wired in both dashboard destinations');
});

test('circular user profiles carry the tiny border everywhere', () => {
  const bordered = (rel, needle) => {
    const src = read(rel);
    assert.ok(src.includes(needle), `${rel} lost its avatar border (${needle})`);
  };
  bordered('ui/screens/PublicProfileScreen.kt', '.border(1.5.dp, tokens.accent.copy(alpha = 0.4f), CircleShape)');
  bordered('ui/screens/ForumScreens.kt', '.border(1.5.dp, tokens.accent.copy(alpha = 0.4f), CircleShape)');
  bordered('ui/screens/ContributorScreen.kt', '.border(1.5.dp, tokens.accent.copy(alpha = 0.4f), CircleShape)');
  bordered('ui/screens/ExploreScreen.kt', '.border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)');
  bordered('ui/screens/PortalPages.kt', '.border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)');
  bordered('ui/screens/UserDashboardScreen.kt', 'Modifier.size(64.dp).border(1.5.dp');
  bordered('ui/screens/UserProfileScreen.kt', 'Modifier.size(96.dp).border(1.5.dp');
  bordered('ui/components/RegisterForm.kt', '.border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)');
  bordered('ui/editorial/EditorialComponents.kt', 'Modifier.size(56.dp).border(1.5.dp');
  assert.match(read('ui/screens/SettingsScreen.kt'), /border = BorderStroke\(1\.5\.dp, MaterialTheme\.colorScheme\.outline\)/,
    'the settings header avatar lost its border');
});

test('the follower counter shows on profile surfaces', () => {
  assert.match(CLIENT, /suspend fun getFollowerCount/, 'no count query exists');
  assert.match(CLIENT, /count=exact/, 'the count is not exact');
  assert.match(CLIENT, /Content-Range/, 'the total is not read from the header');
  assert.match(PROFILE, /public_profile_followers/, 'the public profile hides the counter');
  assert.match(PROFILE, /loadFollowerCount/, 'the public profile never loads it');
  assert.match(AUTHOR, /author_followers/, 'the writer page hides the counter');
  assert.match(HOST, /getFollowerCount\("user"/, 'no user count is wired');
  assert.match(HOST, /getFollowerCount\("author"/, 'no author count is wired');
  const dash = read('ui/screens/UserDashboardScreen.kt');
  assert.match(dash, /dashboard_followers/, 'the dashboard hides the counter');
  const own = read('ui/screens/UserProfileScreen.kt');
  assert.match(own, /profile_followers/, 'the own-profile screen hides the counter');
  const vm = read('ui/viewmodel/ReaderWorkspaceViewModel.kt');
  assert.match(vm, /suspend fun followerCount/, 'the workspace view model exposes no count');
});
