'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const DASHBOARD = read(app + 'ui/screens/UserDashboardScreen.kt');
const HOST = read(app + 'ui/reader/ReaderNavHost.kt');
const PREFS = read(app + 'data/preferences/UserPreferencesRepository.kt');
const MODELS = read(app + 'data/model/Models.kt');
const MAIN_VM = read(app + 'ui/viewmodel/MainViewModels.kt');
const SETTINGS = read(app + 'ui/screens/SettingsScreen.kt');

test('the content tab filters books in their own tab', () => {
  assert.match(DASHBOARD, /private enum class ContentFilter \{ All, Articles, Songs, Books \}/,
    'books are a fourth filter beside all, articles and songs');
  assert.match(DASHBOARD, /selected = filter == ContentFilter\.Books/,
    'the book chip follows the filter');
  assert.match(DASHBOARD, /label = \{ Text\(t\("বই"\), fontFamily = LocalAppFont.current\) \}/,
    'and says so in the reader language');
  assert.match(DASHBOARD, /filter != ContentFilter\.Songs && filter != ContentFilter\.Books/,
    'the book tab does not mix in articles');
  assert.match(DASHBOARD, /filter != ContentFilter\.Articles && filter != ContentFilter\.Books/,
    'nor songs');
  assert.match(DASHBOARD, /ContentFilter\.Books -> t\("এখনো কোনো বই জমা দেননি।"\)/,
    'an empty book tab says no book has been submitted yet');
  assert.match(DASHBOARD, /private fun BookRowCard\(book: SupabaseClient\.ReaderBookSummary\)/,
    'one shared row draws every book');
  assert.match(DASHBOARD, /BookRowCard\(book\)/, 'and both lists use it');
});

test('the summary counts the books beside articles and songs', () => {
  assert.match(DASHBOARD, /MetricCard\(t\("বই"\), booksCount\?\.toString\(\) \?: "—", Icons\.Default\.MenuBook/,
    'the books card falls back to a dash until they load');
  assert.match(DASHBOARD, /booksCount = if \(bookLoadError\) null else bookSummaries\?\.size/,
    'the home summary receives the loaded count, or nothing on failure');
  assert.match(DASHBOARD, /LaunchedEffect\(user\?\.id, loading\)/,
    'books load with the rest of the dashboard, not only on the content tab');
  assert.match(DASHBOARD, /myReaderBooks\(\)/, 'from the same reader-books call as before');
});

test('the first-open guide spotlights the real dashboard controls', () => {
  assert.match(DASHBOARD, /private fun dashboardTutorialSteps\(\): List<SpotlightTutorialStep>/,
    'the steps are built like the forum guide');
  assert.match(DASHBOARD, /testTag = "dashboard_tutorial"/, 'under its own tag');
  assert.match(DASHBOARD, /tNow\("আপনার ড্যাশবোর্ডে স্বাগতম"\)/, 'opening on a welcome');
  for (const anchor of ['profile', 'metrics', 'sections', 'add', 'nav_content', 'nav_comments']) {
    assert.ok(DASHBOARD.includes(`spotlightAnchor("${anchor}"`), `${anchor} is anchored`);
  }
  assert.match(DASHBOARD, /pagerState\.currentPage == TAB_HOME && dashboardStep < 0 && dashboardSteps\.isEmpty\(\)/,
    'it starts only once the home tab is showing, anchors included');
  assert.match(DASHBOARD, /dashboardTutorialComplete: Boolean = true/,
    'the screen is gated on the persisted flag');
});

test('finishing or skipping the guide persists, and settings can replay it', () => {
  assert.match(MODELS, /val dashboardTutorialComplete: Boolean = false/, 'the flag rides on the preferences');
  assert.match(PREFS, /DASHBOARD_TUTORIAL_COMPLETE = booleanPreferencesKey\("dashboard_tutorial_complete"\)/,
    'in its own key');
  assert.match(PREFS, /suspend fun markDashboardTutorialComplete\(\)/, 'finished writes true');
  assert.match(PREFS, /suspend fun resetDashboardTutorial\(\)/, 'replay writes false');
  assert.match(MAIN_VM, /fun replayDashboardTutorial\(\)/, 'the settings view model exposes the replay');
  assert.equal((HOST.match(/dashboardTutorialComplete = readerPreferences\.dashboardTutorialComplete/g) || []).length, 2,
    'both dashboard routes pass the flag');
  assert.equal((HOST.match(/markDashboardTutorialComplete\(\)/g) || []).length, 2,
    'and both persist a finish');
  assert.match(SETTINGS, /testTag = "settings_replay_dashboard_tutorial"/, 'the settings row exists');
  assert.match(SETTINGS, /t\("ড্যাশবোর্ড গাইড আবার দেখুন"\)/, 'in the reader language');
  assert.match(HOST, /onReplayDashboardTutorial = \{/, 'the host wires the row');
  assert.match(HOST, /ReaderRoute\.dashboard\("home"\)/,
    'and replays onto the dashboard home tab, where the guide begins');
});
