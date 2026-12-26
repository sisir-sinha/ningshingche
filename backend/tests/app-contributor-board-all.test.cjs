'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const REPO = read(app + 'data/portal/PortalRepository.kt');
const VM = read(app + 'ui/reader/ReaderViewModels.kt');
const MIGRATION = read('backend/supabase/migrations/059_contributor_board_all_profiles.sql');

test('the board lists every profile, scored or not', () => {
  assert.ok(!MIGRATION.includes('::integer > 0'),
    'nobody is filtered out for having no points this month');
  assert.match(MIGRATION, /from public\.profiles p/,
    'the board is built from the profiles themselves');
  assert.match(MIGRATION, /order by \(score ->> 'points'\)::integer desc/,
    'scorers still stand first, by their points');
  assert.match(MIGRATION, /cross join lateral \(select public\.contributor_score\(p\.id, span\[1\], span\[2\]\) as score\) s/,
    'every profile still carries its own score — zero when it earned none');
  assert.match(MIGRATION, /least\(coalesce\(p_limit, 200\), 200\)/,
    'with room for the whole community at the server ceiling');
});

test('the app asks for the whole board on the full page, five on home', () => {
  assert.match(REPO, /suspend fun contributorBoard\(limit: Int = 200\)/,
    'the full board page asks for everyone');
  assert.match(REPO, /limit\.coerceIn\(1, 200\)/,
    'and the client ceiling matches the server\'s');
  assert.match(VM, /HOME_CONTRIBUTOR_COUNT = 5/,
    'the home section stays the top five, as its preview always was');
  assert.match(VM, /repository\.contributorBoard\(limit = HOME_CONTRIBUTOR_COUNT\)/,
    'still fed by the same board, now with the quiet readers below the scorers');
});
