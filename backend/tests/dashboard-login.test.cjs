'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const backend = path.join(__dirname, '..');
const assets = path.join(backend, 'assets', 'js');
const html = fs.readFileSync(path.join(backend, 'index.html'), 'utf8');
const login = fs.readFileSync(path.join(assets, 'login.js'), 'utf8');
const auth = fs.readFileSync(path.join(assets, 'auth.js'), 'utf8');
const api = fs.readFileSync(path.join(assets, 'api.js'), 'utf8');
const utils = fs.readFileSync(path.join(assets, 'utils.js'), 'utf8');

test('the backend editorial dashboard is a login-only page', () => {
  assert.match(html, /id="login-view" class="login-screen"/);
  assert.match(html, /id="login-form"/);
  assert.match(html, /assets\/js\/login\.js/);
  assert.doesNotMatch(html, /admin123|value="admin"/);
  for (const removed of [
    'id="app-view"', 'id="sidebar"', 'id="global-search"',
    'assets/js/app.js', 'hashchange', 'window.location.hash', '#/dashboard',
  ]) assert.ok(!html.includes(removed), `the login page must not contain ${removed}`);
});

test('backend login retains NC auth/API and has no hash router', () => {
  assert.match(login, /NC\.auth\.login/);
  assert.match(auth, /NC\.api\.rpc\('dashboard_login'/);
  assert.match(api, /async function rpc/);
  assert.match(utils, /function uuid/);
  for (const source of [login, auth, api, utils]) {
    for (const removed of ['routeTo', 'getHashRoute', 'location.hash', 'hashchange']) {
      assert.ok(!source.includes(removed), `login dependencies must not contain ${removed}`);
    }
  }
});

function storage() {
  const values = new Map();
  return {
    getItem: (key) => values.has(key) ? values.get(key) : null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: (key) => values.delete(key),
  };
}

function bootLogin() {
  const listeners = {};
  const calls = [];
  const button = {
    dataset: {}, innerHTML: 'Sign in', disabled: false,
    setAttribute() {}, removeAttribute() {},
  };
  const form = {
    elements: {
      username: { value: '  editor  ' },
      password: { value: 'secret', select() {} },
      remember: { checked: true },
    },
    addEventListener: (name, callback) => { listeners[name] = callback; },
    querySelector: () => button,
    reset() {},
  };
  const message = { textContent: '', classList: { add() {}, remove() {} } };
  const error = { textContent: '', classList: { add() {}, remove() {} } };
  const password = form.elements.password;
  const sandbox = {
    console, navigator: { userAgent: 'login-test' },
    AbortController, DOMException, FormData, Blob, URL, URLSearchParams, Intl, TextEncoder,
    setTimeout: () => 1, clearTimeout() {}, dispatchEvent: () => true,
    CustomEvent: class CustomEvent { constructor(type, options) { this.type = type; this.detail = options?.detail; } },
    document: {
      readyState: 'complete',
      getElementById: (id) => ({ 'login-form': form, 'login-message': message, 'login-error': error, 'login-password': password }[id] || null),
      querySelector: () => null,
    },
    sessionStorage: storage(), localStorage: storage(),
    crypto: { randomUUID: () => 'session-id' },
    fetch: async (url, options) => {
      calls.push({ url, options });
      return {
        ok: true, status: 200, headers: { get: () => 'application/json' },
        text: async () => JSON.stringify([{
          ok: true, token: 'token', expires_at: '2035-01-01T00:00:00Z',
          user: { id: 'user-id', username: 'editor', role: 'Editor' },
        }]),
      };
    },
  };
  sandbox.window = sandbox;
  vm.createContext(sandbox);
  for (const name of ['config.js', 'utils.js', 'auth.js', 'api.js', 'login.js']) {
    vm.runInContext(fs.readFileSync(path.join(assets, name), 'utf8'), sandbox, { filename: name });
  }
  return { sandbox, calls, message, submit: listeners.submit };
}

test('backend login uses dashboard_login through NC.api and preserves the session format', async () => {
  const { sandbox, calls, message, submit } = bootLogin();
  await submit({ preventDefault() {} });
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, 'https://slcpvmpsynkqdozvlsii.supabase.co/rest/v1/rpc/dashboard_login');
  assert.equal(calls[0].options.method, 'POST');
  assert.deepEqual(JSON.parse(calls[0].options.body), {
    p_username: 'editor', p_password: 'secret', p_remember: true, p_user_agent: 'login-test',
  });
  const saved = JSON.parse(sandbox.localStorage.getItem('nc:admin-session'));
  assert.equal(saved.version, 2);
  assert.equal(saved.token, 'token');
  assert.equal(saved.user.username, 'editor');
  assert.equal(saved.remember, true);
  assert.equal(saved.session, undefined);
  assert.equal(sandbox.sessionStorage.getItem('nc:admin-session'), null);
  assert.equal(sandbox.NC.state.session.token, 'token');
  assert.match(message.textContent, /Signed in successfully/);
});
