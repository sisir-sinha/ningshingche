const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '../..');
const read = (name) => fs.readFileSync(path.join(root, name), 'utf8');
const forum = read('backend/supabase/migrations/069_forum_discussion_approval.sql');
const approval = read('backend/supabase/migrations/070_ugc_admin_approval.sql');
const reads = read('backend/supabase/migrations/071_published_ugc_reads.sql');

test('reader songs are forced to Pending and public reads require Published', () => {
  assert.match(approval, /add column if not exists status text not null default 'Published'/);
  assert.match(approval, /new\.status := 'Pending'/);
  assert.match(approval, /using \(status = 'Published'\)/);
  assert.match(approval, /and status = 'Pending'/);
  assert.match(approval, /dashboard_review_music/);
  assert.match(approval, /dashboard_music_submissions/);
});

test('owner song history is separated from the public table policy', () => {
  assert.match(approval, /create or replace function public\.my_music_tracks\(\)/);
  assert.match(approval, /where t\.user_id = auth\.uid\(\)/);
  assert.match(approval, /grant execute on function public\.my_music_tracks\(\) to authenticated/);
  const android = read('app/src/main/java/com/ningshingche/app/data/remote/SupabaseClient.kt');
  assert.match(android, /rpc\/my_music_tracks/);
  assert.match(android, /put\("status", "Pending"\)/);
});

test('new article comments publish immediately without changing old rows', () => {
  assert.match(approval, /create trigger article_comment_publication_guard\s+before insert/);
  assert.match(approval, /new\.status := 'Publish'/);
  assert.match(approval, /and status = 'Publish'/);
  assert.doesNotMatch(approval, /update public\.comments[^;]*Unpublish/i);
  const android = read('app/src/main/java/com/ningshingche/app/data/portal/PortalRepository.kt');
  const web = read('../NingshingChe-Web/src/vue/readerApi.ts');
  assert.match(android, /status = "Publish"/);
  assert.match(web, /status: 'Publish'/);
  assert.match(read('app/src/main/java/com/ningshingche/app/ui/reader/ReaderViewModels.kt'), /refreshedComments/);
  assert.match(read('../NingshingChe-Web/src/vue/pages/ArticlePage.vue'), /await refreshComments\(\)/);
});

test('new forum discussions remain Draft until a forum moderator publishes them', () => {
  assert.match(forum, /new\.status := 'Draft'/);
  assert.match(forum, /values\s*\(category\.id, auth\.uid\(\), clean_title, clean_body, 'Draft'/);
  assert.match(forum, /forum_discussions_approval_status_check/);
  const dashboard = read('backend/assets/js/forum.js');
  assert.match(dashboard, /Approve & publish/);
  assert.match(dashboard, /Awaiting approval/);
  assert.match(forum, /forum_notify_new_discussion_on_approval/);
  assert.match(forum, /old\.status = 'Draft' and new\.status = 'Publish'/);
});

test('security-definer public reads and interactions exclude unpublished content', () => {
  assert.match(reads, /and t\.status = 'Published'/);
  assert.match(reads, /create or replace function public\.public_profile/);
  assert.match(reads, /create or replace function public\.profile_items/);
  assert.match(reads, /content is not published/);
  assert.match(reads, /no such published track/);
  assert.match(reads, /create or replace function public\.forum_react/);
  assert.match(reads, /where r\.id = p_reply_id and d\.status = 'Publish'/);
  assert.match(reads, /create or replace function public\.forum_overview/);
  assert.match(reads, /create or replace function public\.forum_activity/);
  const profileItems = reads.slice(reads.indexOf('create or replace function public.profile_items'), reads.indexOf('create or replace function public.music_listened_seconds'));
  assert.match(profileItems, /from public\.forum_replies r\s+join public\.forum_discussions d on d\.id = r\.discussion_id/);
  const contributorScore = reads.slice(reads.indexOf('create or replace function public.contributor_score'), reads.indexOf('drop function if exists public.user_view_series'));
  assert.match(contributorScore, /forum_reply_count as[\s\S]*?join public\.forum_discussions d on d\.id = r\.discussion_id/);
  assert.match(contributorScore, /reaction_count as[\s\S]*?join public\.forum_discussions d on d\.id = r\.discussion_id/);
  const webContent = read('../NingshingChe-Web/src/server/content.ts');
  assert.match(webContent, /filters: \{ status: 'eq\.Published' \}/);
  const androidApi = read('app/src/main/java/com/ningshingche/app/data/portal/PortalApi.kt');
  assert.match(androidApi, /@Query\("status"\) status: String = "eq\.Published"/);
});
