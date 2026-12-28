// The FCM server half (migrations 065–066 + the push-notify edge function):
// a device-token registry guarded to each reader's own rows, a database
// trigger that calls the edge function the moment a notification is
// written, and a dependency-free function that exchanges a service-account
// JWT for an FCM access token and sends a high-priority data message to
// every device the recipient registered. Until the Firebase secrets exist
// the function answers 200 and sends nothing.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const MIG = (n) => fs.readFileSync(
  path.join(__dirname, '..', 'supabase', 'migrations', `${n}.sql`), 'utf8');
const FN = fs.readFileSync(
  path.join(__dirname, '..', 'supabase', 'functions', 'push-notify', 'index.ts'), 'utf8');

test('device tokens are registered per reader, guarded to their own rows', () => {
  const sql = MIG('065_device_tokens');
  assert.match(sql, /create table if not exists public\.device_tokens/, 'the registry exists');
  assert.match(sql, /token text not null unique/, 'one row per installed copy');
  assert.match(sql, /references auth\.users/, 'tokens belong to accounts');
  assert.match(sql, /enable row level security/, 'RLS is on');
  assert.match(sql, /for select[\s\S]*?user_id = auth\.uid\(\)/, 'readable only by their owner');
  assert.match(sql, /for insert[\s\S]*?user_id = auth\.uid\(\)/, 'writable only by their owner');
});

test('every new notification calls the push function at once', () => {
  const sql = MIG('066_push_trigger');
  assert.match(sql, /create extension if not exists pg_net/, 'pg_net carries the call');
  assert.match(sql, /after insert on public\.user_notifications/, 'the trigger watches inserts');
  assert.match(sql, /net\.http_post\(/, 'fire-and-forget HTTP from the database');
  assert.match(sql, /functions\/v1\/push-notify/, 'to the push-notify function');
  assert.match(sql, /push_webhook_secret/, 'with the shared secret from Vault');
  assert.match(sql, /row_to_json\(NEW\)/, 'carrying the whole new row');
});

test('the function is dependency-free and safe before Firebase exists', () => {
  assert.ok(!/^import .*from/m.test(FN), 'no imports at all: nothing heavy can fail the boot');
  assert.match(FN, /x-webhook-secret/, 'the shared secret gates it');
  assert.match(FN, /fcm_not_configured/, 'unconfigured answers 200 and sends nothing');
  assert.match(FN, /device_tokens/, 'it reads the recipient devices');
  assert.match(FN, /fcm\.googleapis\.com\/v1\/projects/, 'FCM HTTP v1');
  assert.match(FN, /priority: "HIGH"/, 'high priority wakes a dozing phone');
  assert.match(FN, /UNREGISTERED/, 'dead tokens are pruned');
  assert.match(FN, /forum_discussion/, 'routing mirrors the app (forum)');
  assert.match(FN, /followed_article/, 'routing mirrors the app (followed article)');
});
