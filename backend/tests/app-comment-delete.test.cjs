'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const API = read(app + 'data/portal/PortalApi.kt');
const REPO = read(app + 'data/portal/PortalRepository.kt');
const MODELS = read(app + 'data/portal/PortalModels.kt');
const DTOS = read(app + 'data/portal/PortalDtos.kt');
const VM = read(app + 'ui/reader/ReaderViewModels.kt');
const ARTICLE = read(app + 'ui/reader/ArticleScreen.kt');
const FORUM = read(app + 'ui/screens/ForumScreens.kt');
const MIGRATION = read('backend/supabase/migrations/057_article_comment_tombstone.sql');
const FORUM_MIGRATION = read('backend/supabase/migrations/058_forum_reply_tombstone.sql');

test('a reader removes their own article comment through a checked RPC', () => {
  assert.match(MIGRATION, /create or replace function public\.delete_my_article_comment\(p_id uuid\)/,
    'the migration defines the owner remove');
  assert.match(MIGRATION, /security definer/,
    'the function runs past the staff-only DELETE policy, as the forum remove does');
  assert.match(MIGRATION, /target\.user_id is null or target\.user_id <> auth\.uid\(\)/,
    'and refuses any row that is not the caller\'s');
  assert.match(MIGRATION, /update public\.comments c set status = 'Deleted' where c\.id = target\.id/,
    'leaving the row standing as a tombstone instead of erasing it');
  assert.match(MIGRATION, /create policy comments_deleted_read on public\.comments/,
    'readable by everyone, so the mark shows on every reader\'s screen');
  assert.match(MIGRATION, /grant execute on function public\.delete_my_article_comment\(uuid\) to authenticated/,
    'signed-in readers may call it');
  assert.match(API, /@POST\("rpc\/delete_my_article_comment"\)/,
    'the app calls the same RPC');
  assert.match(DTOS, /data class ArticleCommentDeletionDto\(/,
    'with the answer it returns');
});

test('the app carries the author to the card and only offers removal there', () => {
  assert.match(MODELS, /val userId: String = ""/,
    'the comment model keeps who wrote it');
  assert.match(MODELS, /status = status\.orEmpty\(\)\.ifBlank \{ "Publish" \}/,
    'and whether the row still stands or is its writer\'s tombstone');
  assert.match(REPO, /status = "in\.\(Publish,Deleted\)"/,
    'the thread reads published comments and their tombstones together');
  assert.match(REPO, /suspend fun deleteArticleComment\(commentId: String\)/,
    'the repository exposes the removal');
  assert.match(VM, /fun deleteComment\(commentId: String\)/,
    'the article view model performs it');
  assert.match(VM, /ready\.comments\.none \{ it\.id == id && it\.userId == accountId \}/,
    'refusing before the call when the row is not the signed-in reader\'s');
  assert.match(VM, /it\.copy\(status = "Deleted"\)/,
    'turning the row into its tombstone in place once the server has removed it');
  assert.match(ARTICLE, /mine = viewerId\.isNotBlank\(\) && comment\.userId == viewerId/,
    'the card knows its own comments');
  assert.match(ARTICLE, /testTag\("article_comment_delete"\)/,
    'and offers the remove on those alone');
  assert.match(ARTICLE, /testTag\("article_comment_deleted"\)/,
    'a removed comment showing its writer\'s mark instead of the words');
  assert.match(ARTICLE, /t\("\{1\} মন্তব্য মুছে ফেলেছেন।", comment\.name\)/,
    'named, the way the owner asked: the writer deleted this comment');
});

test('forum replies keep their removal and gain the same mark', () => {
  assert.match(API, /@POST\("rpc\/forum_delete_reply"\)/,
    'the forum delete RPC is still called');
  assert.match(FORUM, /testTag\("forum_answer_delete"\)/,
    'and the inline remove still stands on the reader\'s own answers');
  assert.match(FORUM_MIGRATION, /true as is_deleted/,
    'the thread RPC hands removed answers over as tombstones');
  assert.match(FORUM_MIGRATION, /'' as body/,
    'with their words blanked before they leave the server');
  assert.match(FORUM_MIGRATION, /public\.forum_author_visible\(r\.user_id\)/,
    'still hidden from a reader who blocked the writer');
  assert.match(DTOS, /@Json\(name = "is_deleted"\) val isDeleted/,
    'the app reads the mark');
  assert.match(MODELS, /val isDeleted: Boolean = false/,
    'and carries it on the answer');
  assert.match(FORUM, /testTag\("forum_deleted_answer"\)/,
    'drawn as one quiet row where the answer stood');
  assert.match(FORUM, /t\("\{1\} উত্তর মুছে ফেলেছেন।", name\)/,
    'named, the way the owner asked: the writer deleted this reply');
  assert.match(FORUM, /reply\.copy\(isDeleted = true\)/,
    'and a fresh removal becomes its tombstone before the thread is re-read');
});
