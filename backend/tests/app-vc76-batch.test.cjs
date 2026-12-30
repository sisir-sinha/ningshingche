/**
 * vc76 guards: every admin-approval submit (song, book, article,
 * discussion) confirms with the waiting-for-approval modal before the
 * form moves on — and the modal dismisses into the original next step.
 */
'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..', '..');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');
const KT = 'app/src/main/java/com/ningshingche/app';

test('the waiting-approval modal says what is happening and dismisses cleanly', () => {
  const dialog = read(KT + '/ui/components/WaitingApprovalDialog.kt');
  assert.match(dialog, /fun WaitingApprovalDialog\(/, 'the shared dialog exists');
  assert.match(dialog, /waiting_approval_modal/, 'it carries its test tag');
  assert.match(dialog, /অ্যাডমিন অনুমোদনের অপেক্ষায়/, 'the title names the wait');
  assert.match(dialog, /onDismissRequest = onDismiss/, 'back/outside dismisses');
  assert.match(dialog, /Icons\.Default\.Schedule/, 'the header badge is the waiting clock');
  assert.match(dialog, /Icons\.Default\.Close/, 'the header has a close affordance');
  assert.match(dialog, /text = message/, 'the caller wording is the body');
  assert.match(dialog, /t\("ঠিক আছে"\)/, 'the confirm button is the standard OK');
});

test('New Song waits on the modal, then lands on the content tab', () => {
  const screen = read(KT + '/ui/screens/NewMusicScreen.kt');
  assert.match(screen, /import com\.ningshingche\.app\.ui\.components\.WaitingApprovalDialog/, 'the dialog is imported');
  assert.match(screen, /waitingApprovalMessage/, 'the success message is held for the modal');
  assert.match(screen, /waitingApprovalMessage = text/, 'the VM confirmation becomes the modal body');
  assert.match(screen, /WaitingApprovalDialog\(/, 'the modal renders');
  assert.match(screen, /waitingApprovalMessage = null\s*\n\s*onSubmitted\(\)/,
    'dismissing clears the modal and only then moves on');
});

test('New Article waits on the modal, then lands on the content tab', () => {
  const screen = read(KT + '/ui/screens/NewArticleScreen.kt');
  assert.match(screen, /import com\.ningshingche\.app\.ui\.components\.WaitingApprovalDialog/, 'the dialog is imported');
  assert.match(screen, /waitingApprovalMessage = text/, 'the VM confirmation becomes the modal body');
  assert.match(screen, /WaitingApprovalDialog\(/, 'the modal renders');
  assert.match(screen, /waitingApprovalMessage = null\s*\n\s*onSubmitted\(\)/,
    'dismissing clears the modal and only then moves on');
});

test('New Book waits on the modal, then lands where a submit always landed', () => {
  const screen = read(KT + '/ui/screens/NewBookScreen.kt');
  assert.match(screen, /import com\.ningshingche\.app\.ui\.components\.WaitingApprovalDialog/, 'the dialog is imported');
  assert.match(screen, /waitingApproval = true/, 'a successful RPC raises the modal');
  assert.match(screen, /বই জমা হয়েছে। অ্যাডমিন অনুমোদনের পর এটি প্রকাশিত হবে।/, 'with the book wording');
  assert.match(screen, /WaitingApprovalDialog\(/, 'the modal renders');
  assert.match(screen, /waitingApproval = false\s*\n\s*onSubmitted\(\)/,
    'dismissing clears the modal and only then moves on');
});

test('a Draft discussion waits on the modal, then returns to the forum', () => {
  const screen = read(KT + '/ui/screens/ForumScreens.kt');
  assert.match(screen, /import com\.ningshingche\.app\.ui\.components\.WaitingApprovalDialog/, 'the dialog is imported');
  assert.match(screen, /created\.discussion\.status == "Draft"/, 'the draft branch is the approval path');
  assert.match(screen, /showWaitingApproval = true/, 'and it raises the modal');
  assert.match(screen, /WaitingApprovalDialog\(/, 'the modal renders');
  assert.match(screen, /message = postNotice/, 'with the pending-review wording');
  assert.match(screen, /showWaitingApproval = false\s*\n\s*onBackClick\(\)/,
    'dismissing returns to the list the writer came from');
  // A published discussion still goes straight to its thread.
  assert.match(screen, /onPosted\(created\)/, 'the live path is untouched');
});
