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
const MIGRATION = read('backend/supabase/migrations/056_article_comment_delete.sql');

test('a reader removes their own article comment through a checked RPC', () => {
  assert.match(MIGRATION, /create or replace function public\.delete_my_article_comment\(p_id uuid\)/,
    'the migration defines the owner delete');
  assert.match(MIGRATION, /security definer/,
    'the function runs past the staff-only DELETE policy, as the forum delete does');
  assert.match(MIGRATION, /target\.user_id is null or target\.user_id <> auth\.uid\(\)/,
    'and refuses any row that is not the caller\'s');
  assert.match(MIGRATION, /delete from public\.comments c where c\.id = target\.id/,
    'removing exactly that one comment');
  assert.match(MIGRATION, /grant execute on function public\.delete_my_article_comment\(uuid\) to authenticated/,
    'signed-in readers may call it');
  assert.match(MIGRATION, /revoke execute on function public\.delete_my_article_comment\(uuid\) from anon/,
    'guests may not');
  assert.match(API, /@POST\("rpc\/delete_my_article_comment"\)/,
    'the app calls the same RPC');
  assert.match(DTOS, /data class ArticleCommentDeletionDto\(/,
    'with the answer it returns');
});

test('the app carries the author to the card and only offers removal there', () => {
  assert.match(MODELS, /val userId: String = ""/,
    'the comment model keeps who wrote it');
  assert.match(MODELS, /userId = userId\.orEmpty\(\)/,
    'from the row the server sent');
  assert.match(REPO, /suspend fun deleteArticleComment\(commentId: String\)/,
    'the repository exposes the removal');
  assert.match(REPO, /api\.deleteArticleComment\(mapOf\("p_id" to clean\)\)/,
    'and a blank answer is a failure, not a silent success');
  assert.match(VM, /fun deleteComment\(commentId: String\)/,
    'the article view model performs it');
  assert.match(VM, /ready\.comments\.none \{ it\.id == id && it\.userId == accountId \}/,
    'refusing before the call when the row is not the signed-in reader\'s');
  assert.match(VM, /comments = current\.comments\.filterNot \{ it\.id == id \}/,
    'taking the row off the screen once the server has removed it');
  assert.match(ARTICLE, /mine = viewerId\.isNotBlank\(\) && comment\.userId == viewerId/,
    'the card knows its own comments');
  assert.match(ARTICLE, /testTag\("article_comment_delete"\)/,
    'and offers the remove on those alone');
  assert.match(ARTICLE, /testTag\("article_comment_delete_yes"\)/,
    'asked once, in place, before it goes');
});

test('forum replies keep their existing removal', () => {
  assert.match(API, /@POST\("rpc\/forum_delete_reply"\)/,
    'the forum delete RPC is still called');
  assert.match(FORUM, /testTag\("forum_answer_delete"\)/,
    'and the inline remove still stands on the reader\'s own answers');
});
