/**
 * vc74 batch guards: Add Song artist/album pictures, Add Book category
 * dropdown + cover upload, small review notices, and the games dataset
 * backend (migration 075: tables, RLS, permission, seeded rows matching
 * the shipped CSVs; app reads with cache + CSV fallback; dashboard
 * editor registered).
 */
'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..', '..');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');
const KT = 'app/src/main/java/com/ningshingche/app';

test('Add Song carries artist and album pictures end to end', () => {
  const screen = read(KT + '/ui/screens/NewMusicScreen.kt');
  assert.match(screen, /var artistPic/, 'the form holds the artist picture');
  assert.match(screen, /var albumPic/, 'the form holds the album picture');
  assert.match(screen, /শিল্পীর ছবি নির্বাচন/, 'the artist picture picker is offered');
  assert.match(screen, /অ্যালবামের ছবি নির্বাচন/, 'the album picture picker is offered');
  assert.match(screen, /submitMusic\(title, artist, album, MusicGenres\.join\(genres\), audio, cover, artistPic, albumPic, context\)/,
    'the submit passes both pictures');

  const vm = read(KT + '/ui/viewmodel/ReaderWorkspaceViewModel.kt');
  assert.match(vm, /artistImageUri: Uri\? = null/, 'submitMusic takes the artist picture');
  assert.match(vm, /albumImageUri: Uri\? = null/, 'submitMusic takes the album picture');
  assert.match(vm, /"music_artist"/, 'the artist picture uploads under its own name prefix');
  assert.match(vm, /"music_album"/, 'the album picture uploads under its own name prefix');
  assert.match(vm, /artistImageUrl = artistImageUrl/, 'the artist URL reaches the record');
  assert.match(vm, /albumImageUrl = albumImageUrl/, 'the album URL reaches the record');

  const client = read(KT + '/data/remote/SupabaseClient.kt');
  assert.match(client, /artistImageUrl: String = ""/, 'the client accepts the artist URL');
  assert.match(client, /albumImageUrl: String = ""/, 'the client accepts the album URL');
  assert.match(client, /put\("artist_image", record\.artistImage\)/, 'the payload writes artist_image');
  assert.match(client, /put\("album_image", record\.albumImage\)/, 'the payload writes album_image');

  const models = read(KT + '/data/remote/InboxModels.kt');
  assert.match(models, /val artistImage: String = ""/, 'the record carries the artist picture');
  assert.match(models, /val albumImage: String = ""/, 'the record carries the album picture');
  assert.match(models, /json\.optString\("artist_image", ""\)/, 'the record reads artist_image');
  assert.match(models, /json\.optString\("album_image", ""\)/, 'the record reads album_image');
});

test('Add Book offers backend categories and a cover picture', () => {
  const screen = read(KT + '/ui/screens/NewBookScreen.kt');
  assert.match(screen, /var cover by remember/, 'the form holds the cover picture');
  assert.match(screen, /book_cover_pick/, 'the cover picker is on the form');
  assert.match(screen, /বইয়ের কভার ছবি নির্বাচন/, 'the cover picker is labelled');
  assert.match(screen, /book_category/, 'the category field carries its tag');
  assert.match(screen, /DropdownMenu\(/, 'categories come from a dropdown, not free text');
  assert.match(screen, /viewModel\.pdfBookCategories\(\)/, 'the categories are fetched from the backend');
  assert.match(screen, /"p_image", coverUrl/, 'the cover URL rides the submit RPC');
  assert.match(screen, /ImgBbUploader\.uploadFromUri\(context, chosenCover/, 'the cover uploads to the image host');
  assert.match(screen, /বিভাগ বাছাই করুন/, 'the dropdown asks to choose a category');

  const vm = read(KT + '/ui/viewmodel/ReaderWorkspaceViewModel.kt');
  assert.match(vm, /suspend fun pdfBookCategories\(\)/, 'the view model exposes the backend categories');
  assert.match(vm, /supabaseClient\.getPdfBookCategories\(\)/, 'through the client');

  const client = read(KT + '/data/remote/SupabaseClient.kt');
  assert.match(client, /suspend fun getPdfBookCategories\(\)/, 'the client reads the category list');
  assert.match(client, /\/pdf_books\?select=category/, 'from the backend book table');
  assert.match(client, /Form\.NFC/, 'Bengali spellings are normalised before de-duplication');
});

test('the review notices on the submit forms are small', () => {
  const article = read(KT + '/ui/screens/NewArticleScreen.kt');
  const book = read(KT + '/ui/screens/NewBookScreen.kt');
  const music = read(KT + '/ui/screens/NewMusicScreen.kt');
  for (const [name, source] of [['article', article], ['book', book], ['music', music]]) {
    assert.match(source, /fontSize = textSize\(12\)/, `${name} notice is small`);
    assert.match(source, /lineHeight = leading\(12\)/, `${name} notice keeps the scaled leading`);
  }
  assert.match(music, /গান সম্পাদকীয় পর্যালোচনার পর যুক্ত হবে।/, 'the song notice is on the form');
});

test('migration 075 builds the games tables with the app rules as checks', () => {
  const sql = read('backend/supabase/migrations/075_games_datasets.sql');
  assert.match(sql, /create table if not exists public\.word_tangle_words/, 'the word table exists');
  assert.match(sql, /create table if not exists public\.manipuri_quiz_questions/, 'the quiz table exists');
  assert.match(sql, /position\(' ' in word\) = 0/, 'a word may not contain a space');
  assert.match(sql, /level between 1 and 3/, 'word levels are 1..3');
  assert.match(sql, /difficulty between 1 and 3/, 'quiz difficulties are 1..3');
  assert.match(sql, /answer_index between 0 and 3/, 'the answer index is 0..3');
  assert.match(sql, /cardinality\(options\) = 4/, 'exactly four options');
  assert.match(sql, /is_active boolean not null default true/, 'rows can be taken offline');
  assert.match(sql, /word_tangle_words_public_read/, 'words are publicly readable when live');
  assert.match(sql, /manipuri_quiz_public_read/, 'questions are publicly readable when live');
  assert.match(sql, /dashboard_has_permission\('games'\)/, 'writes need the games permission');
  assert.match(sql, /'games'/, 'the games key joins the allow-list');
  assert.match(sql, /'forum', 'galleries'/, '031\'s keys survive the new allow-list');
  assert.match(sql, /'registered-users'/, '008\'s key survives too');

  const wordInserts = sql.match(/insert into public\.word_tangle_words\(/g) || [];
  const quizInserts = sql.match(/insert into public\.manipuri_quiz_questions\(/g) || [];
  assert.equal(wordInserts.length, 216, 'the shipped word bank is seeded');
  assert.equal(quizInserts.length, 243, 'the shipped quiz bank is seeded');
});

test('the app reads the live banks with the CSV contract and a cache', () => {
  const client = read(KT + '/data/remote/SupabaseClient.kt');
  assert.match(client, /suspend fun getWordTangleWords\(\)/, 'the word bank has a live read');
  assert.match(client, /suspend fun getManipuriQuizQuestions\(\)/, 'the quiz bank has a live read');
  assert.match(client, /\/word_tangle_words"/, 'the words read their table');
  assert.match(client, /\/manipuri_quiz_questions"/, 'the questions read their table');
  assert.match(client, /is_active=eq\.true/, 'only live rows are dealt');
  assert.match(client, /options\.distinct\(\)\.size != options\.size/, 'duplicate options are skipped');

  const store = read(KT + '/games/GameDatasetStore.kt');
  assert.match(store, /object GameDatasetStore/, 'the last-good cache exists');
  assert.match(store, /fun loadWords\(context: Context\)/, 'cached words load');
  assert.match(store, /fun saveQuiz\(context: Context/, 'fresh questions are cached');

  const wordScreen = read(KT + '/ui/screens/WordGameScreen.kt');
  assert.match(wordScreen, /GameDatasetStore\.loadWords\(context\)/, 'Word Tangle paints from the cache first');
  assert.match(wordScreen, /getWordTangleWords\(\)/, 'and refreshes from Supabase');
  assert.match(wordScreen, /ifEmpty \{ WordLogic\.FALLBACK_WORDS \}/, 'the shipped fallback remains');
  assert.match(wordScreen, /remember\(userId\)/, 'the opening deal is not redrawn by a refresh');

  const quizScreen = read(KT + '/ui/screens/QuizGameScreen.kt');
  assert.match(quizScreen, /GameDatasetStore\.loadQuiz\(context\)/, 'the quiz paints from the cache first');
  assert.match(quizScreen, /getManipuriQuizQuestions\(\)/, 'and refreshes from Supabase');
  assert.match(quizScreen, /remember\(userId\)/, 'the dealt game is not redrawn by a refresh');
});

test('the dashboard edits both datasets under the games permission', () => {
  const games = read('backend/assets/js/games.js');
  assert.match(games, /gameWords/, 'the words dataset is wired');
  assert.match(games, /gameQuiz/, 'the quiz dataset is wired');
  assert.match(games, /is_active/, 'rows can be taken offline');

  const config = read('backend/assets/js/config.js');
  assert.match(config, /gameWords: 'word_tangle_words'/, 'the config maps the words key');
  assert.match(config, /gameQuiz: 'manipuri_quiz_questions'/, 'the config maps the quiz key');
  assert.match(config, /\{ id: 'games',/, 'the sidebar carries Game Datasets');

  const index = read('backend/index.html');
  assert.match(index, /assets\/js\/games\.js/, 'the page script is loaded');

  const setup = read('backend/setup.html');
  assert.match(setup, /'gameWords', 'word_tangle_words'/, 'the setup check lists the words table');
  assert.match(setup, /'gameQuiz', 'manipuri_quiz_questions'/, 'and the quiz table');
});
