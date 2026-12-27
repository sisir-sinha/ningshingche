'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const HOME = read(app + 'ui/reader/HomeScreen.kt');
const HOST = read(app + 'ui/reader/ReaderNavHost.kt');
const SETTINGS = read(app + 'ui/screens/SettingsScreen.kt');
const PREFS = read(app + 'data/preferences/UserPreferencesRepository.kt');
const MODEL = read(app + 'data/model/Models.kt');
const VM = read(app + 'ui/viewmodel/MainViewModels.kt');

test('the home guide is remembered per reader, like the forum and dashboard guides', () => {
  assert.match(MODEL, /val homeTutorialComplete: Boolean = false/,
    'the preference carries the flag');
  assert.match(PREFS, /HOME_TUTORIAL_COMPLETE = booleanPreferencesKey\("home_tutorial_complete"\)/,
    'under its own key');
  assert.match(PREFS, /suspend fun markHomeTutorialComplete\(\)/,
    'finished or skipped marks it');
  assert.match(PREFS, /suspend fun resetHomeTutorial\(\)/,
    'and Settings replay clears it again');
  assert.match(VM, /fun replayHomeTutorial\(\)/,
    'through the settings view model, beside the other replays');
});

test('the guide runs only when the home page itself is opened', () => {
  assert.match(HOME, /homeTutorialComplete: Boolean = true/,
    'the screen defaults to already-guided, so nothing else changes');
  assert.match(HOME, /LaunchedEffect\(state\) \{[\s\S]{0,600}homeTutorialSteps\(/,
    'it starts from the feed arriving on this page, never before');
  assert.match(HOME, /if \(!homeTutorialComplete && homeStep < 0 && homeSteps\.isEmpty\(\)\)/,
    'only until it has been finished or skipped');
  assert.match(HOME, /testTag = "home_tutorial"/,
    'and walks with the shared spotlight overlay');
  assert.match(HOST, /homeTutorialComplete = readerPreferences\.homeTutorialComplete/,
    'the navigation host feeds it the stored flag');
  assert.match(HOST, /markHomeTutorialComplete\(\)/,
    'and finishing writes the flag back');
});

test('the steps name the real home controls, in reading order', () => {
  assert.match(HOME, /private fun homeTutorialSteps\(/,
    'the steps are built on this screen');
  assert.match(HOME, /spotlightAnchor\("account", homeTutorialTargets\)/,
    'the avatar button in the top bar');
  assert.match(HOME, /spotlightAnchor\("notifications", homeTutorialTargets\)/,
    'the notifications bell beside it (home search was replaced by the bell)');
  assert.match(HOME, /spotlightAnchor\("hero", tutorialTargets\)/,
    'the cover-story carousel');
  assert.match(HOME, /spotlightAnchor\("categories", tutorialTargets\)/,
    'the category cards');
  assert.match(HOME, /spotlightAnchor\("latest", tutorialTargets\)/,
    'the latest articles heading');
  assert.match(HOME, /tNow\("হোম গাইডে স্বাগতম"\)/,
    'opening with a welcome, like the forum guide');
  assert.match(HOME, /if \(hasHero\) \{/,
    'sections this feed cannot offer are left out, as on the forum page');
});

test('Settings can replay the home guide onto the home page', () => {
  assert.match(SETTINGS, /onReplayHomeTutorial: \(\) -> Unit = \{\}/,
    'the settings screen takes the replay');
  assert.match(SETTINGS, /testTag = "settings_replay_home_tutorial"/,
    'in the guide section, beside the other guides');
  assert.match(SETTINGS, /t\("হোম গাইড আবার দেখুন"\)/,
    'named for the reader');
  assert.match(HOST, /onReplayHomeTutorial = \{/,
    'the host wires it');
  assert.match(HOST, /settingsViewModel\.replayHomeTutorial\(\)/,
    'clearing the flag first');
  assert.match(HOST, /navController\.navigate\(ReaderRoute\.Home\) \{/,
    'then opening the home page, where the guide belongs');
});
