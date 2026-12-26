'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = p => fs.readFileSync(path.join(root, p), 'utf8');
const app = 'app/src/main/java/com/ningshingche/app/';
const ACTIVITY = read(app + 'MainActivity.kt');
const HOST = read(app + 'ui/reader/ReaderNavHost.kt');
const HOLD = read(app + 'ui/reader/KeyboardHold.kt');
const FORUM = read(app + 'ui/screens/ForumScreens.kt');
const NEW_ARTICLE = read(app + 'ui/screens/NewArticleScreen.kt');

test('the first Back press only puts the keyboard away, on every screen', () => {
  assert.match(ACTIVITY, /override fun dispatchKeyEvent\(event: KeyEvent\): Boolean/,
    'the activity intercepts the key before any screen handler can fire');
  assert.match(ACTIVITY, /event\.keyCode == KeyEvent\.KEYCODE_BACK/,
    'for the button, on the first down only');
  assert.match(ACTIVITY, /WindowInsetsCompat\.Type\.ime\(\)/,
    'asking the window itself whether the keyboard is up');
  assert.match(ACTIVITY, /\.hide\(WindowInsetsCompat\.Type\.ime\(\)\)/,
    'and putting it away without touching focus or navigation');
  assert.match(HOST, /With the keyboard up, Back's first job is to put it away/,
    'the gesture path keeps the same promise on handler-less screens');
});

test('the forum reply box holds the keyboard until Cancel or Back', () => {
  assert.match(HOLD, /object KeyboardHold \{/,
    'one plain flag both readers check at event time');
  assert.match(HOST, /changedToDown\(\) \} && !KeyboardHold\.active/,
    'a stray tap on the thread cannot hide the keyboard while composing');
  assert.match(FORUM, /SideEffect \{ KeyboardHold\.active = composerOpen \}/,
    'the hold follows the box open and closed');
  assert.match(FORUM, /onDispose \{ KeyboardHold\.active = false \}/,
    'and never outlives the thread screen');
  assert.match(ACTIVITY, /!KeyboardHold\.active && event\.action == KeyEvent\.ACTION_DOWN/,
    'the activity intercept stands aside so the thread stages its own Back');
  assert.match(FORUM, /BackHandler\(enabled = keyboardUp\) \{ editor\.dismiss\(\) \}/,
    'whose first stage is still the keyboard, through the editor blur');
});

test('the hold is the reply box alone — other editors keep the tap rule', () => {
  assert.ok(!NEW_ARTICLE.includes('KeyboardHold'),
    'the article editor does not hold its keyboard');
});
