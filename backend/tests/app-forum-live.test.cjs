'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');

const FILE = 'app/src/main/java/com/ningshingche/app/ui/screens/ForumScreens.kt';

function sourceExcerptStart(text, needle) {
  const index = text.indexOf(needle);
  assert.notEqual(index, -1, `missing: ${needle}`);
  return index;
}

function readSourceExcerpt(text, startNeedle, endNeedle) {
  const start = sourceExcerptStart(text, startNeedle);
  const end = start <= sourceExcerptStart(text, endNeedle)
    ? sourceExcerptStart(text, endNeedle)
    : text.length;
  return text.slice(start, end);
}

test('open discussion tracks the server: every few seconds the thread is re-read and a fresh row lands instantly', () => {
  const src = fs.readFileSync(FILE, 'utf8');
  const live = readSourceExcerpt(
    src,
    'LaunchedEffect(discussionId) {',
    'val jumpToLiveNotice'
  );

  const pollStart = live.indexOf('delay(FORUM_LIVE_POLL_MS)');
  const reloadStart = live.indexOf('loadThread(discussionId, false)');
  assert.ok(pollStart >= 0 && reloadStart > pollStart, 'the open page keeps re-reading the server');
  assert.match(live, /val fresh = loadThread\(discussionId, false\)\.getOrNull\(\)/);
  assert.match(live, /holder\.thread = fresh/, 'the fresh thread replaces the screen state at once');

  const diff = live.indexOf('val before = current.replies.associateBy');
  assert.ok(diff > reloadStart, 'the fresh rows are diffed against what was on screen');
  assert.match(live, /old == null/, 'a row that was not on screen is a live arrival');
  assert.match(live, /!reply\.isMine/, 'your own just-posted row does not raise the notice');
  assert.match(
    live,
    /old\.myReaction == reply\.myReaction[\s\S]*?old\.likes != reply\.likes/,
    'counts that moved without your own reaction tap are a live arrival'
  );
  assert.match(live, /liveNotice = ForumLiveNotice/, 'an arrival raises the top notice');
});

test('the top notice, tapped, scrolls straight to the answer, reply or reaction and lights it', () => {
  const src = fs.readFileSync(FILE, 'utf8');
  const jumpAt = sourceExcerptStart(src, 'val jumpToLiveNotice');
  const jump = src.slice(jumpAt, jumpAt + 1600);
  assert.match(jump, /expandedThreads = expandedThreads \+ ancestor\.id/, 'a nested reply opens its hiding thread first');
  assert.match(jump, /threadListState\.animateScrollToItem\(index \+ 2\)/, 'the page scrolls to the answer line');
  assert.match(jump, /highlightId = notice\.reply\.id/, 'the arrival is lit after arrival');

  assert.match(src, /\.testTag\("forum_live_notice"\)/);
  assert.match(src, /private fun ForumLiveNotice\(/);
  assert.match(src, /Icons\.Default\.Notifications/);
  assert.match(readSourceExcerpt(src, 'private fun ForumLiveNotice(', 'ForumDeletedAnswer'), /onClick = onClick/);

  const card = readSourceExcerpt(src, 'private fun ForumAnswerCard(', 'private fun ForumNestedReply');
  assert.match(card, /accentSoft else MaterialTheme\.colorScheme\.surface/, 'the answer div lights in a different colour');
  assert.match(card, /highlighted = highlightId == nested\.id/, 'the reply div lights in a different colour');

  const nested = readSourceExcerpt(src, 'private fun ForumNestedReply(', 'private fun ForumAnswerActions');
  assert.match(nested, /if \(highlighted\) tokens\.accentSoft else tokens\.surfaceSunken/, 'the reply div is the lit line');

  // The highlight stands for a measured while, then the page looks normal again.
  const expiry = readSourceExcerpt(src, 'LaunchedEffect(highlightId)', 'val jumpToLiveNotice');
  assert.match(expiry, /delay\(FORUM_HIGHLIGHT_MS\)/);
  assert.match(expiry, /highlightId = ""/);
});

test('re-read pauses when the page is not the active composition', () => {
  const src = fs.readFileSync(FILE, 'utf8');
  // A LaunchedEffect(discussionId) composition runs only while the thread
  // page is composed; leaving the page cancels the effect, so no reads
  // happen behind other screens.
  const live = readSourceExcerpt(src, 'Live arrivals:', 'val jumpToLiveNotice');
  assert.match(live, /LaunchedEffect\(discussionId\)/, 'the loop is keyed to the discussion composition');
});
