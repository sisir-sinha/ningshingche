'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const dir = 'app/src/main/java/com/ningshingche/app/';

test('terms are saved and loaded locally per account and version, not through the network', () => {
  const vm = read(dir + 'ui/viewmodel/ReaderWorkspaceViewModel.kt');
  const section = vm.slice(vm.indexOf('    fun refreshTermsAcceptance()'), vm.indexOf('    private var metricsOwnerId:'));
  assert.match(section, /termsAcceptedFor\(requestedFor, TERMS_VERSION\)\.first\(\)/);
  assert.match(section, /preferencesRepository\.acceptTerms\(TERMS_VERSION, requestedFor\)/);
  assert.doesNotMatch(section, /supabaseClient\.|portalRepository\./);
  assert.match(section, /termsRevision != revision/);
  const prefs = read(dir + 'data/preferences/UserPreferencesRepository.kt');
  assert.match(prefs, /stringPreferencesKey\(localTermsAccountKey\(accountId\)\)/);
  const nav = read(dir + 'ui/reader/ReaderNavHost.kt');
  assert.match(nav, /val localTermsAccepted = key\(consentOwner\)/);
  assert.equal((nav.match(/termsAccepted = localTermsAccepted/g) || []).length, 4);
});

test('agreement does not automatically send a pending submission or comment', () => {
  for (const [file, end] of [
    ['ui/screens/NewArticleScreen.kt', 'onDismiss = { showTerms = false }'],
    ['ui/screens/NewMusicScreen.kt', 'onDismiss = { showTerms = false }'],
    ['ui/screens/NewBookScreen.kt', 'onDismiss = { showTerms = false }'],
    ['ui/reader/ArticleScreen.kt', 'onDismiss = { termsPrompt = false }'],
  ]) {
    const content = read(dir + file);
    const start = content.lastIndexOf('onAccept = {');
    const handler = content.slice(start, content.indexOf(end, start));
    assert.ok(start >= 0, file);
    assert.doesNotMatch(handler, /submitArticle\(|submitMusic\(|submit\(\)|postComment\(|supabaseClient\.|portalRepository\./, file);
  }
});

test('the later backend migration removes only acceptance checks, retaining safeguards', () => {
  const sql = read('backend/supabase/migrations/053_local_only_terms.sql');
  assert.doesNotMatch(sql, /has_accepted_current_terms\(/);
  assert.match(sql, /md5\(prosrc\)/);
  assert.match(sql, /moderation_restricted\(me,area\)/);
  assert.match(sql, /moderation_restricted\(me,'forum'\)/);
  assert.match(sql, /moderation_restricted\(me,'publishing'\)/);
  assert.match(sql, /new\.user_id is distinct from me/);
  assert.match(sql, /'Pending'/);
});
