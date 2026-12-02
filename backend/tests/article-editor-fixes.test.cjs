'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
const source = 'app/src/main/java/com/ningshingche/app/';

test('HTML view decodes the WebView JSON result before switching', () => {
  const editor = read(source + 'ui/components/HtmlContentEditor.kt');
  const decoder = read(source + 'ui/components/EditorJavascriptResult.kt');
  assert.match(decoder, /JSONTokener\(raw\)\.nextValue\(\) as\? String/);
  assert.match(editor, /val html = unescapeJsString\(raw\)\s*if \(html != null\) \{[\s\S]*?onValueChange\(html\)[\s\S]*?htmlMode = true/);
  assert.doesNotMatch(editor, /ছবি ImgBB-তে আপলোড হয়/);
});

test('article tools have undo redo and paste before bold and an extra row', () => {
  const editor = read(source + 'ui/components/HtmlContentEditor.kt');
  const toolbar = editor.slice(editor.indexOf('Column(modifier = modifier'), editor.indexOf('if (htmlMode) {\n            OutlinedTextField'));
  assert.ok(toolbar.indexOf('run("undo")') < toolbar.indexOf('run("redo")'));
  assert.ok(toolbar.indexOf('run("redo")') < toolbar.indexOf('pasteClipboard()'));
  assert.ok(toolbar.indexOf('pasteClipboard()') < toolbar.indexOf('run("bold")'));
  for (const cmd of ['insertOrderedList', 'insertUnorderedList', 'strikeThrough']) assert.ok(toolbar.includes(`run("${cmd}")`));
  assert.match(toolbar, /if \(!compact && !htmlMode\) \{\s*Row\(/);
});

test('unavailable article endpoint is not reported as an internet failure', () => {
  const client = read(source + 'data/remote/SupabaseClient.kt');
  const vm = read(source + 'ui/viewmodel/ReaderWorkspaceViewModel.kt');
  const part = client.slice(client.indexOf('suspend fun submitReaderArticle('), client.indexOf('suspend fun ', client.indexOf('suspend fun submitReaderArticle(') + 20));
  assert.match(part, /response.code == 404 \|\| body.contains\("PGRST202"/);
  assert.match(part, /ArticleSubmissionUnavailableException\(\)/);
  assert.match(vm, /is ArticleSubmissionUnavailableException ->\s*tNow\("প্রবন্ধ জমা দেওয়ার সার্ভার সেবা চালু নেই/);
});
