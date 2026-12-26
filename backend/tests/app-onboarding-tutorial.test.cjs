'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const uiRoot = path.join(__dirname, '../../app/src/main/java/com/ningshingche/app/ui');
const readUi = file => fs.readFileSync(path.join(uiRoot, file), 'utf8');
const readRoot = file => fs.readFileSync(path.join(__dirname, '../..', file), 'utf8');

const flow = readUi('screens/FirstRunFlow.kt');
const walkthrough = readUi('screens/FeatureWalkthroughScreen.kt');
const consent = readUi('screens/ConsentPoliciesScreen.kt');
const welcome = readUi('screens/WelcomeOnboardingScreen.kt');
const player = readUi('components/MusicPlayer.kt');
const forum = readUi('screens/ForumScreens.kt');
const spotlight = readUi('components/SpotlightTutorial.kt');
const settings = readUi('screens/SettingsScreen.kt');
const host = readUi('reader/ReaderNavHost.kt');
const models = readRoot('app/src/main/java/com/ningshingche/app/data/model/Models.kt');
const prefs = readRoot('app/src/main/java/com/ningshingche/app/data/preferences/UserPreferencesRepository.kt');
const viewModels = readRoot('app/src/main/java/com/ningshingche/app/ui/viewmodel/MainViewModels.kt');

test('first-run flow is five steps ending in mandatory consent', () => {
  assert.match(flow, /const val FIRST_RUN_STEPS = 5/);
  assert.match(flow, /FeatureWalkthroughScreen\(/);
  assert.match(flow, /ConsentPoliciesScreen\(/);
  assert.match(flow, /acceptOnboardingPolicies/);
  assert.match(flow, /completeOnFinish = false/);
  assert.match(welcome, /completeOnFinish: Boolean = true/);
  assert.match(flow, /total = FIRST_RUN_STEPS/);
});

test('walkthrough is a swipeable pager of the four app pillars with progress', () => {
  assert.match(walkthrough, /HorizontalPager\(/);
  assert.match(walkthrough, /rememberPagerState\(pageCount = \{ pages\.size \}\)/);
  for (const icon of ['MenuBook', 'MusicNote', 'Forum', 'AccountBalance']) {
    assert.match(walkthrough, new RegExp(`Icons\\.Default\\.${icon}`));
  }
  assert.match(walkthrough, /testTag\("walkthrough_next_button"\)/);
  assert.match(walkthrough, /testTag\("walkthrough_skip_button"\)/);
  assert.match(walkthrough, /animateScrollToPage\(currentPage \+ 1\)/);
});

test('consent screen starts unchecked, gates the button, and links every policy', () => {
  assert.match(consent, /mutableStateOf\(false\)/);
  assert.match(consent, /termsChecked && privacyChecked && guidelinesChecked && deletionChecked/);
  assert.match(consent, /enabled = allChecked/);
  assert.match(consent, /PRIVACY_POLICY_URL = "https:\/\/ningshingche\.com\/privacy-policy"/);
  assert.match(consent, /SiteContact\.ACCOUNT_DELETION_URL/);
  assert.match(consent, /SiteContact\.TERMS_URL/);
  assert.match(consent, /Role\.Checkbox/);
  for (const banned of ['নগ্ন বা অশ্লীল', 'ভুল তথ্য', 'অশালীন ভাষা', 'হয়রানি', 'স্প্যাম']) {
    assert.ok(consent.includes(banned), banned);
  }
});

test('consent and tutorial completion persist, with replay paths from Settings', () => {
  assert.match(models, /musicTutorialComplete: Boolean = false/);
  assert.match(models, /policiesAcceptedVersion: String = ""/);
  assert.match(prefs, /MUSIC_TUTORIAL_COMPLETE = booleanPreferencesKey\("music_tutorial_complete"\)/);
  assert.match(prefs, /suspend fun markMusicTutorialComplete\(\)/);
  assert.match(prefs, /suspend fun resetMusicTutorial\(\)/);
  assert.match(prefs, /suspend fun markPoliciesAccepted\(version: String\)/);
  assert.match(viewModels, /fun acceptOnboardingPolicies\(onDone: \(\) -> Unit = \{\}\)/);
  assert.match(viewModels, /supabaseClient\.acceptCurrentTerms\(\)/);
  assert.match(viewModels, /fun replayMusicTutorial\(\)/);
  assert.match(settings, /testTag = "settings_replay_onboarding"/);
  assert.match(settings, /testTag = "settings_replay_music_tutorial"/);
  assert.match(host, /onReplayOnboarding = \{ navController\.navigate\(ReaderRoute\.FirstRun\) \}/);
  assert.match(host, /app\.musicController\.expand\(\)/);
});

test('player tutorial spotlights the real controls and persists completion', () => {
  assert.match(player, /fun MusicFullPlayerOverlay\(/);
  assert.match(player, /musicTutorialComplete/);
  assert.match(player, /private fun playerTutorialSteps\(track: MusicTrack\)/);
  for (const key of ['playpause', 'prev', 'next', 'seek', 'cover', 'sleep', 'lyrics', 'menu', 'queue', 'like', 'download']) {
    assert.ok(player.includes(`tutorialAnchor("${key}"`), key);
  }
  assert.match(player, /track\.videoLink\.isNotBlank\(\)/);
  assert.match(player, /track\.artist\.isNotBlank\(\)/);
  assert.match(player, /track\.album\.isNotBlank\(\)/);
  assert.match(player, /private fun PlayerTutorialOverlay\(/);
  assert.match(player, /PathFillType\.EvenOdd/);
  assert.match(player, /testTag\("music_player_tutorial"\)/);
  assert.match(host, /musicTutorialComplete = readerPreferences\.musicTutorialComplete/);
  assert.match(host, /markMusicTutorialComplete\(\)/);
});

test('forum guide shows only on the forum page, over its real controls, and persists', () => {
  assert.match(spotlight, /fun Modifier\.spotlightAnchor\(/);
  assert.match(spotlight, /data class SpotlightTutorialStep\(/);
  assert.match(spotlight, /fun SpotlightTutorialOverlay\(/);
  assert.match(forum, /private fun forumTutorialSteps\(/);
  assert.match(forum, /forumTutorialComplete: Boolean = true/);
  assert.match(forum, /LaunchedEffect\(overview\)/);
  for (const key of ['search', 'rooms', 'order', 'discussion', 'create']) {
    assert.ok(forum.includes(`spotlightAnchor("${key}"`), key);
  }
  assert.match(forum, /itemsIndexed\(loaded\.latest/);
  assert.match(forum, /testTag = "forum_tutorial"/);
  assert.match(models, /forumTutorialComplete: Boolean = false/);
  assert.match(prefs, /FORUM_TUTORIAL_COMPLETE = booleanPreferencesKey\("forum_tutorial_complete"\)/);
  assert.match(prefs, /suspend fun markForumTutorialComplete\(\)/);
  assert.match(prefs, /suspend fun resetForumTutorial\(\)/);
  assert.match(settings, /testTag = "settings_replay_forum_tutorial"/);
  assert.match(host, /forumTutorialComplete = readerPreferences\.forumTutorialComplete/);
  assert.match(host, /markForumTutorialComplete\(\)/);
  assert.match(host, /onReplayForumTutorial = \{/);
});
