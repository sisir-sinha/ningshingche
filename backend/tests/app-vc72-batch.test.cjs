'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../..');
const read = (p) => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';

// The follow-up batch: swiping between a reader's profile tabs, saves that
// belong to the account (migration 073) with their count on the drawer row,
// a contributors board that only lists readers with at least ten points,
// and reusable viewers with no download button.

test('saves live on the account, per user, behind RLS (073)', () => {
  const sql = read('backend/supabase/migrations/073_user_saved_articles.sql');
  assert.match(sql, /create table if not exists public\.user_saved_articles/);
  assert.match(sql, /user_id uuid not null references auth\.users \(id\) on delete cascade/);
  assert.match(sql, /article_id uuid not null references public\.blogs \(id\) on delete cascade/);
  assert.match(sql, /primary key \(user_id, article_id\)/);
  assert.match(sql, /alter table public\.user_saved_articles enable row level security/);
  assert.match(sql, /user_saved_select_own[\s\S]*using \(user_id = auth\.uid\(\)\)/);
  assert.match(sql, /user_saved_insert_own[\s\S]*with check \(user_id = auth\.uid\(\)\)/);
  assert.match(sql, /user_saved_delete_own[\s\S]*using \(user_id = auth\.uid\(\)\)/);
  assert.match(sql, /grant select, insert, delete on public\.user_saved_articles to authenticated/);
});

test('the app reads and writes the account saves, fail-open like follows', () => {
  const client = read(app + 'data/remote/SupabaseClient.kt');
  assert.match(client, /suspend fun getMySavedArticleIds\(\)/);
  assert.match(client, /\/user_saved_articles\?select=article_id/);
  assert.match(client, /suspend fun saveArticleToAccount\(articleId: String\)/);
  assert.match(client, /resolution=ignore-duplicates,return=minimal/);
  assert.match(client, /suspend fun unsaveArticleFromAccount\(articleId: String\)/);
  const vm = read(app + 'ui/viewmodel/MainViewModels.kt');
  assert.match(vm, /fun setAccount\(id: String\?\)/, 'sign-in hands the account to the saved state');
  assert.match(vm, /val localOnly = repository\.getAllBookmarks\(\)\.first\(\)/, 'guest saves travel up once');
  assert.match(vm, /val departing = _remoteIds\.value/, 'the departing account is remembered');
  assert.match(vm, /repository\.removeLocalBookmarks\(departing\)/,
    'its saves leave the device cache instead of uploading to the next account');
  assert.match(vm, /fetchRemoteSaved = \{ supabaseClient\.getMySavedArticleIds\(\)\.getOrDefault\(emptySet\(\)\) \}/);
  assert.match(vm, /saveRemote = \{ id -> supabaseClient\.saveArticleToAccount\(id\)\.getOrDefault\(false\) \}/);
  assert.match(vm, /unsaveRemote = \{ id -> supabaseClient\.unsaveArticleFromAccount\(id\)\.getOrDefault\(false\) \}/);
  assert.match(vm, /savedArticlesViewModel: SavedArticlesViewModel\? = null/,
    'the Saved page unsaves through the shared state, account copy included');
  const repo = read(app + 'data/repository/ArticleRepository.kt');
  assert.match(repo, /suspend fun ensureLocalBookmarks\(articleIds: Set<String>\)/,
    'account saves are mirrored into the offline cache');
  assert.match(repo, /suspend fun removeLocalBookmarks\(articleIds: Set<String>\)/,
    'and can leave the cache when the account leaves');
  const nav = read(app + 'ui/reader/ReaderNavHost.kt');
  assert.match(nav, /savedArticlesViewModel\.setAccount\(uid\)/, 'the nav host follows the session');
  assert.match(nav, /bookmarksViewModel\.savedArticlesViewModel = savedArticlesViewModel/);
});

test('the drawer Saved row carries the count', () => {
  const drawer = read(app + 'ui/components/PortalDrawer.kt');
  assert.match(drawer, /savedCount: Int = 0/, 'the count is a parameter with a silent default');
  assert.match(drawer, /tNow\("সংরক্ষিত \(\{1\}\)", toBengaliNumeral\(savedCount\)\)/);
  assert.match(drawer, /tNow\("সংরক্ষিত"\)/, 'zero saves keeps the plain label');
  const nav = read(app + 'ui/reader/ReaderNavHost.kt');
  assert.match(nav, /savedCount = savedIds\.size/, 'fed from the shared saved state');
});

test('the contributors board hides readers under ten points', () => {
  const board = read(app + 'ui/screens/ContributorScreen.kt');
  assert.match(board, /private const val CONTRIBUTOR_MIN_POINTS = 10/);
  assert.match(board, /board!!\.contributors\.filter \{ it\.points >= CONTRIBUTOR_MIN_POINTS \}/);
});

test('swiping sideways on a public profile changes its tab', () => {
  const profile = read(app + 'ui/screens/PublicProfileScreen.kt');
  assert.match(profile, /detectHorizontalDragGestures\(/, 'a horizontal swipe is recognised');
  assert.match(profile, /dragTotal <= -threshold -> activeTab \+ 1/, 'swipe left goes to the next tab');
  assert.match(profile, /dragTotal >= threshold -> activeTab - 1/, 'swipe right goes back');
  assert.match(profile, /selectedTab = target/, 'and the tab actually changes');
  assert.match(profile, /listState\.animateScrollToItem\(0\)/, 'landing at the top of the new tab');
  assert.match(profile, /testTag\("public_profile_tabs"\)/, 'the tab bar itself stays');
});

test('the reusable viewers have no download button', () => {
  const viewer = read(app + 'ui/components/AttachmentViewer.kt');
  assert.doesNotMatch(viewer, /attachment_download/, 'no download button on attachments');
  assert.doesNotMatch(viewer, /Icons\.Default\.Download/);
  assert.doesNotMatch(viewer, /saveAttachmentToDownloads/);
  assert.match(viewer, /PdfHelper\.downloadAttachment\(context, attachment\.url, attachment\.downloadName\)/,
    'a PDF attachment is still fetched to the cache so it can be shown');
  assert.match(viewer, /testTag\("attachment_close"\)/, 'close stays');

  const pdf = read(app + 'ui/screens/PdfViewerScreen.kt');
  assert.doesNotMatch(pdf, /viewModel\.downloadPdf\(\)/, 'no download button in the book reader');
  assert.doesNotMatch(pdf, /Icons\.Default\.Download/);
  assert.match(pdf, /Icons\.Default\.Settings/, 'settings stay');
  assert.match(pdf, /viewModel\.openExternally\(\)/, 'open-in-another-app stays');
  assert.match(pdf, /viewModel\.sharePdf\(\)/, 'share stays');

  // The library list is not a viewer: its own download stays as it was.
  const library = read(app + 'ui/screens/PdfArchiveScreen.kt');
  assert.match(library, /PdfHelper\.savePdfToDownloads/, 'the library row still downloads');
});
