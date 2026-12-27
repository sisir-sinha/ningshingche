'use strict';

/**
 * Tests for the dashboard's Database map: the generated catalog and the page
 * that renders it (assets/js/schema.js).
 *
 * Two failure modes this file exists to catch.
 *
 * 1. The catalog goes stale against the SQL. That is the same class of bug the
 *    language templates had: a generated asset that nothing rebuilds, so the
 *    screen quietly shows an older world than the code. The first test therefore
 *    runs the generator with --check, which is also what the Pages workflow runs.
 *
 * 2. The catalog is complete but says the wrong thing about access. Moderators
 *    decide who can block, report, hide a reply or clear a deletion request from
 *    this page, so the map must agree with the migrations: `forum` is what unlocks
 *    the report queue, `settings` is what unlocks the language files, and a table
 *    whose writes only happen inside a security-definer function must be shown as
 *    read-only rather than offering a Save button that RLS would refuse.
 *
 * Needs jsdom, and skips itself without it:
 *     npm install --no-save jsdom && node --test backend/tests/
 */

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');

let JSDOM = null;
try {
  // eslint-disable-next-line global-require
  ({ JSDOM } = require('jsdom'));
} catch {
  JSDOM = null;
}

const REPO = path.resolve(__dirname, '..', '..');
const SQL_DIR = path.join(REPO, 'backend', 'supabase', 'migrations');
const CATALOG = path.join(REPO, 'backend', 'assets', 'js', 'schema-catalog.js');
const SCRIPT = path.join(REPO, 'backend', 'assets', 'js', 'schema.js');

function catalog() {
  const source = fs.readFileSync(CATALOG, 'utf8');
  const match = source.match(/window\.NC_SCHEMA_MAP = (\{.*\});/s);
  assert.ok(match, 'schema-catalog.js must assign window.NC_SCHEMA_MAP');
  return JSON.parse(match[1]);
}

function createTableNames() {
  const names = new Set();
  const files = [path.join(REPO, 'backend', 'supabase', 'schema.sql'),
    ...fs.readdirSync(SQL_DIR).filter((name) => name.endsWith('.sql')).map((name) => path.join(SQL_DIR, name))];
  for (const file of files) {
    const sql = fs.readFileSync(file, 'utf8');
    for (const match of sql.matchAll(/create\s+table\s+(?:if\s+not\s+exists\s+)?(?:public|auth|storage)\.([a-z_][a-z0-9_]*)/gi)) {
      names.add(match[1].toLowerCase());
    }
  }
  return names;
}

test('the generated database map matches the SQL', () => {
  const output = execFileSync('python3', ['schema/build_database_map.py', '--check'], { cwd: REPO, encoding: 'utf8' });
  assert.equal(output.trim(), '', 'the committed map is exactly what the generator writes');
});

test('the map covers every table the migrations create', () => {
  const map = catalog();
  const created = createTableNames();
  const known = new Set(map.tables.map((entry) => entry.name));
  const missing = [...created].filter((name) => !known.has(name));
  assert.deepEqual(missing, [], 'every create table statement has an entry');
  assert.ok(map.tables.length >= created.size, 'plus the tables Supabase itself owns');
  assert.equal(map.stats.columns, map.tables.reduce((sum, entry) => sum + entry.columns.length, 0));
  for (const entry of map.tables) {
    assert.ok(entry.columns.length, `${entry.name} should have fields`);
    assert.ok(entry.domain, `${entry.name} needs an area so it is findable in the list`);
    assert.ok(entry.purpose, `${entry.name} needs a one-line explanation`);
    assert.ok(entry.created_in, `${entry.name} should say where it came from`);
    for (const column of entry.columns) {
      assert.notEqual(column.type, '?', `${entry.name}.${column.name} has an unparsed type`);
      assert.ok(column.source, `${entry.name}.${column.name} should name its migration`);
    }
  }
});

test('the entities editors ask about are all present with their state', () => {
  const map = catalog();
  const byName = Object.fromEntries(map.tables.map((entry) => [entry.name, entry]));
  const expected = {
    user_blocks: ['blocker_id', 'blocked_id'],
    content_reports: ['content_type', 'reported_user_id', 'reporter_user_id', 'reason', 'status'],
    content_report_audit: ['report_id', 'action'],
    moderation_account_events: ['target_user_id', 'action'],
    moderation_appeals: ['user_id', 'status'],
    comments: ['blog_id', 'user_id', 'status'],
    forum_replies: ['discussion_id', 'user_id', 'status'],
    submitted_blogs: ['status', 'user_id'],
    account_deletion_requests: ['email', 'status'],
    app_language_files: ['lang', 'csv', 'row_count'],
    profiles: ['id', 'email', 'notifications_enabled'],
    dashboard_roles: ['menu_permissions']
  };
  for (const [table, columns] of Object.entries(expected)) {
    assert.ok(byName[table], `${table} is missing from the map`);
    const names = byName[table].columns.map((column) => column.name);
    for (const column of columns) {
      assert.ok(names.includes(column), `${table}.${column} should be in the map`);
    }
  }
  // The report queue's allowed values come from its CHECK constraints, and the page
  // shows them as chips; losing that silently would leave editors guessing.
  const reasons = byName.content_reports.columns.find((column) => column.name === 'reason');
  assert.deepEqual(reasons.values, ['harassment', 'hate', 'sexual', 'violence', 'spam', 'copyright', 'misinformation', 'other']);
  const reportStatus = byName.content_reports.columns.find((column) => column.name === 'status');
  assert.deepEqual(reportStatus.values, ['open', 'reviewing', 'actioned', 'dismissed']);
});

test('how a row stops being visible is recorded per table', () => {
  const map = catalog();
  const byName = Object.fromEntries(map.tables.map((entry) => [entry.name, entry]));
  // A "deleted" comment or reply is not deleted. 056 hard-deleted a reader's own
  // comment; 057 and 058 replaced that with a tombstone row — status carries the
  // difference, and the map has to show it or a moderator hides the wrong thing.
  const comments = byName.comments.delete_style;
  assert.equal(comments.kind, 'status');
  assert.deepEqual(comments.values, ['Unpublish', 'Deleted'],
    "Unpublish is the moderator's hide, Deleted the writer's removal (057)");
  const replies = byName.forum_replies.delete_style;
  assert.equal(replies.kind, 'status');
  assert.ok(replies.values.includes('Removed'), '058 tombstones a reply as status = Removed');
  assert.ok(replies.values.includes('Unpublish'), 'the dashboard still hides with Unpublish');
  assert.match(replies.note, /stays in the table/);
  // The forum never declared its vocabulary in a CHECK constraint, so the map
  // recovers it from the code that assigns it.
  const replyStatus = byName.forum_replies.columns.find((column) => column.name === 'status');
  assert.deepEqual(replyStatus.values, [], 'no check constraint in the SQL');
  assert.ok(replyStatus.values_sql.includes('Removed'), '058 assigns it');
  assert.ok(replyStatus.values_observed.includes('Unpublish'), 'and forum.js assigns it');
  // blogs.status is constrained to Draft/Publish, so no value can hide an article:
  // a delete there is a real delete.
  assert.equal(byName.blogs.delete_style.kind, 'hard', 'blogs has no hidden status value');
  // Blocks and books are removed for real.
  assert.equal(byName.user_blocks.delete_style.kind, 'hard');
  assert.equal(byName.pdf_books.delete_style.kind, 'hard');
});

test('each table names the dashboard screen that owns it', () => {
  const map = catalog();
  const byName = Object.fromEntries(map.tables.map((entry) => [entry.name, entry]));
  assert.deepEqual(byName.content_reports.screens, ['reports']);
  assert.deepEqual(byName.app_language_files.screens, ['languages']);
  assert.ok(byName.forum_replies.screens.includes('forum'));
  // No screen exists for announcements either, which is the other half of why the
  // key above cannot be granted: menu_permissions.test.cjs refuses an allow-list
  // entry with no menu.
  //
  // 004's allow-list has no key for blocks, roles or appeals: nobody can moderate
  // them from a screen today, which is exactly what this page is for.
  const ownerless = map.tables.filter((entry) => !entry.screens.length).map((entry) => entry.name);
  for (const table of ['user_blocks', 'dashboard_roles', 'moderation_appeals', 'account_deletion_requests']) {
    assert.ok(ownerless.includes(table), `${table} should show up as having no screen`);
  }
  assert.ok(ownerless.length <= map.tables.length / 1.5, 'most tables do have a screen');
});

test('access claims match what the migrations actually grant', () => {
  const map = catalog();
  const byName = Object.fromEntries(map.tables.map((entry) => [entry.name, entry]));
  const allowed = new Set(map.menu_keys);
  assert.ok(allowed.has('forum') && allowed.has('settings'), 'the allow-list should carry the newer menu keys');
  for (const [key, tables] of Object.entries(map.permission_gateways)) {
    assert.ok(tables.length, `“${key}” gates nothing`);
    if (!allowed.has(key)) {
      assert.deepEqual(map.ungratable_permissions, [key], 'only the known announcements defect is ungratable');
    }
  }
  // A live defect the map found, recorded here so it cannot be forgotten:
  // 055_app_announcements.sql gates its only write policy on
  // dashboard_has_permission('announcements'), and no migration ever added that
  // word to dashboard_valid_permissions(). dashboard_save_role filters the list
  // through the allow-list, so the key cannot be granted to anyone — the table is
  // unreachable from the dashboard. The fix belongs with a menu for announcements
  // (see backend/tests/menu-permissions.test.cjs), which is why the map flags it
  // rather than a migration quietly appending it.
  assert.deepEqual(map.ungratable_permissions, ['announcements'],
    'the map must keep reporting the announcements key as ungratable');
  assert.deepEqual(map.permission_gateways.announcements, ['app_announcements']);

  // Reports: read and update for the forum permission, never insert or delete —
  // the app's report_content() RPC is the only writer.
  const reports = byName.content_reports;
  assert.deepEqual(reports.dashboard_write, ['update'], 'the dashboard may only triage a report');
  assert.deepEqual(reports.permission, ['forum']);
  assert.ok(!reports.policies.some((policy) => policy.command === 'delete'), 'no policy deletes reports');

  // Blocks and deletion requests are reader-owned; the dashboard must not look writable.
  assert.deepEqual(byName.user_blocks.dashboard_write, [], 'blocking is the reader’s own setting');
  assert.equal(byName.user_blocks.access_mode, 'rls');
  assert.equal(byName.account_deletion_requests.access_mode, 'rls');

  // Language files are the Settings permission (the same key the Languages page needs).
  assert.deepEqual(byName.app_language_files.permission, ['settings']);
  assert.deepEqual(byName.app_language_files.dashboard_write.sort(), ['delete', 'insert', 'update']);

  // Tables with no policy are reachable only through definer functions; the page
  // relies on access_mode to hide its Save button, so the flag must be justified.
  for (const name of ['dashboard_users', 'content_views', 'moderation_appeals']) {
    const entry = byName[name];
    assert.equal(entry.access_mode, 'rpc-only', `${name} should be marked RPC-only`);
    assert.equal(entry.policies.length, 0, `${name} has no policy in the SQL`);
    assert.ok(entry.rpc.length, `${name} should name the functions that own it`);
  }
  assert.ok(byName.dashboard_users.rpc.some((fn) => fn.writes && fn.name === 'dashboard_save_user'));
  assert.ok(byName.moderation_appeals.rpc.some((fn) => fn.writes && fn.name === 'dashboard_decide_appeal'));
});

test('relationships are recorded in both directions', () => {
  const map = catalog();
  const byName = Object.fromEntries(map.tables.map((entry) => [entry.name, entry]));
  const commentBlog = byName.comments.columns.find((column) => column.name === 'blog_id');
  assert.equal(commentBlog.fk, 'blogs.id');
  assert.ok(byName.blogs.referenced_by.includes('comments.blog_id'), 'blogs should list the comments pointing at it');
  assert.ok(byName.users.referenced_by.includes('comments.user_id'), 'auth.users is referenced by comments');
  assert.ok(byName.profiles.referenced_by.some((ref) => ref.startsWith('forum_')), 'the forum points at profiles');
  const view = map.views.find((entry) => entry.name === 'forum_reply_rows');
  assert.ok(view.reads.includes('forum_replies') && view.reads.includes('profiles'), 'the view should list the tables it reads');
});

test('schema.js', { skip: JSDOM ? false : 'jsdom is not installed (npm install --no-save jsdom)' }, async (t) => {
  /** The same page with fetch stubbed: three tables answer, one is gone, one refuses. */
  function boot() {
    const dom = new JSDOM('<!doctype html><html><body><div id="root"></div><div id="modal-root"></div></body></html>', {
      url: 'https://example.test/dashboard/#/schema',
      runScripts: 'outside-only'
    });
    const { window } = dom;
    const map = catalog();
    const patches = [];
    const toasts = [];
    window.NC_SCHEMA_MAP = map;
    window.NC_CONFIG = {
      app: { requestTimeoutMs: 5000, defaultPageSize: 10 },
      supabase: { url: 'https://project.example.test', restPath: '/rest/v1' },
      tables: Object.fromEntries(map.tables.map((entry) => [entry.name, entry.name])),
      routes: [{ id: 'schema', label: 'Database map', group: 'system', permission: 'settings' }]
    };
    const writable = new Set(['content_reports', 'blogs']);
    window.NC = {
      views: {},
      state: {},
      utils: {
        escapeHTML: (value) => String(value ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;'),
        qs: (selector, root = window.document) => root.querySelector(selector),
        qsa: (selector, root = window.document) => [...root.querySelectorAll(selector)],
        readPreference: (key, fallback) => (window.__store || {})[key] ?? fallback,
        writePreference: (key, value) => { window.__store = { ...(window.__store || {}), [key]: value }; },
        copyText: () => Promise.resolve(),
        debounce: (fn) => fn,
        formatDateTime: (value) => String(value),
        routeTo: (route, params = {}) => { window.__routedTo = { route, params }; },
        number: (value) => String(value),
        bytes: (value) => `${value}B`
      },
      auth: {
        canAccess: (route) => route !== 'nope',
        getAccessToken: () => 'token'
      },
      components: {
        pageHeader: ({ title }) => `<header><h1>${title}</h1></header>`,
        skeleton: () => '<div class="skeleton"></div>',
        emptyState: ({ title }) => `<div class="empty">${title}</div>`,
        errorState: (error, options = {}) => `<div class="error">${options.title || ''}</div>`,
        tableShell: ({ head = '', body = '' }) => `<table><thead>${head}</thead><tbody>${body}</tbody></table>`,
        notice: (message, tone) => `<div class="notice notice-${tone}">${message}</div>`,
        toast: (message, tone) => toasts.push({ message, tone }),
        openModal: ({ content, footer }) => {
          const modal = window.document.createElement('div');
          modal.innerHTML = `${content}${footer || ''}`;
          window.document.querySelector('#modal-root').replaceChildren(modal);
          return { element: modal };
        },
        closeModal: () => window.document.querySelector('#modal-root').replaceChildren(),
        confirm: async () => true
      },
      api: {
        async list(name, options = {}) {
          if (name === 'profiles') {
            const error = new Error('permission denied');
            error.status = 403;
            error.code = '42501';
            throw error;
          }
          if (name === 'reader_activity') {
            const error = new Error('could not find the table');
            error.status = 404;
            error.code = 'PGRST205';
            throw error;
          }
          if (options.filters) {
            return { data: [], count: 0, hasExactCount: true };
          }
          const table = map.tables.find((entry) => entry.name === name);
          const columns = table.columns.map((column) => column.name);
          if (name === 'blogs') {
            // The live site is a newer build than the tracked SQL in one place:
            // a column the migrations never added, and one the page needs missing.
            columns.splice(columns.indexOf('content'), 1);
            columns.push('web_only_field');
          }
          const row = Object.fromEntries(columns.map((column, index) => [column, column === 'id' ? `${name}-${index}` : 'x']));
          return { data: [row], count: 7, hasExactCount: true };
        },
        async insert() { return {}; },
        async request(url, options = {}) {
          if (options.method === 'PATCH') patches.push({ url, body: JSON.parse(options.body) });
          return { data: [] };
        },
        userMessage: (error, fallback) => `${fallback} [${error.message}]`
      }
    };
    window.__writable = writable;
    window.eval(fs.readFileSync(SCRIPT, 'utf8'));
    return { window, root: window.document.querySelector('#root'), patches, toasts };
  }
  const settle = () => new Promise((resolve) => setTimeout(resolve, 40));

  await t.test('lists every table grouped by area, with a status dot per table', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    const items = [...root.querySelectorAll('[data-schema-table]')];
    assert.equal(items.length, catalog().stats.tables, 'one row per table in the map');
    assert.ok(root.querySelectorAll('.schema-group').length >= 5, 'grouped by area');
    assert.ok(root.textContent.includes('People & accounts'), 'the identity area is named');
    assert.ok(root.querySelector('[data-schema-probe]'), 'there is a live check button');
  });

  await t.test('a search over column names finds the table that holds it', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    const search = root.querySelector('[data-schema-search]');
    search.value = 'menu_permissions';
    search.dispatchEvent(new window.Event('input', { bubbles: true }));
    const items = [...root.querySelectorAll('[data-schema-table]')];
    assert.deepEqual(items.map((item) => item.dataset.schemaTable), ['dashboard_roles']);
  });

  await t.test('the fields tab shows type, null, default, allowed values and the SQL comment', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    root.querySelector('[data-schema-table="content_reports"]').click();
    const rows = [...root.querySelectorAll('[data-schema-column]')];
    const names = rows.map((row) => row.dataset.schemaColumn);
    assert.ok(names.includes('reason') && names.includes('content_type'));
    const reason = root.querySelector('[data-schema-column="reason"]');
    assert.equal(reason.querySelectorAll('.schema-values .tag-chip').length, 8, 'the check constraint becomes eight chips');
    assert.ok(root.querySelector('[data-schema-column="content_id"] .schema-doc').textContent.includes('not uuid'), 'the comment from the migration is shown');
    assert.ok(root.querySelector('[data-schema-column="id"]').textContent.includes('primary key'));
    assert.ok(root.textContent.includes('13 fields'), 'the header counts the fields');
  });

  await t.test('a role that cannot write is shown read-only and gets no Save', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    root.querySelector('[data-schema-table="user_blocks"]').click();
    root.querySelector('[data-schema-tab="rows"]').click();
    await settle();
    assert.ok(root.textContent.includes('read-only here'), 'the page explains that this table is not writable');
    assert.ok(!root.querySelector('[data-schema-new]'), 'no insert button on a table the dashboard cannot write');

    // Same story for a table whose writes live inside a definer function.
    root.querySelector('[data-schema-table="dashboard_users"]').click();
    root.querySelector('[data-schema-tab="rows"]').click();
    await settle();
    assert.ok(root.textContent.includes('dashboard_save_user()'), 'the map names the function that writes it');
  });

  await t.test('a patch is sent with the policy-guarded value, and only for a writable table', async () => {
    const { window, root, patches } = boot();
    await window.NC.views.schema.render(root);
    root.querySelector('[data-schema-table="content_reports"]').click();
    root.querySelector('[data-schema-tab="rows"]').click();
    await settle();
    root.querySelector('[data-schema-open]').click();
    const select = root.querySelector('[data-field="status"]');
    select.value = 'actioned';
    await root.querySelector('[data-schema-editor]').dispatchEvent(new window.Event('submit', { bubbles: true, cancelable: true }));
    await settle();
    assert.equal(patches.length, 1, 'one PATCH for the edit');
    assert.deepEqual(patches[0].body.status, 'actioned');
    assert.ok(patches[0].url.includes('/content_reports?'), 'addressed at the table named in the map');
    assert.ok(patches[0].url.includes('id=eq.'), 'filtered by the primary key the map declares');
  });

  await t.test('the live check separates missing, denied and drifting tables', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    root.querySelector('[data-schema-probe]').click();
    await settle();
    await settle();
    const dot = (name) => root.querySelector(`[data-schema-table="${name}"] .schema-dot`).className;
    assert.match(dot('reader_activity'), /is-missing/, 'a table the database does not have');
    assert.match(dot('profiles'), /is-denied/, 'a table this role cannot read');
    assert.match(dot('blogs'), /is-drift/, 'blogs answers with fewer columns than the map declares');
    assert.match(dot('content_reports'), /is-ok|is-drift/);
    assert.ok(root.querySelector('.schema-metrics'), 'the metric cards are still there after the check');
  });

  await t.test('drafting a field produces migration SQL naming the rebuild step', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    root.querySelector('[data-schema-table="content_reports"]').click();
    root.querySelector('[data-schema-tab="draft"]').click();
    root.querySelector('[data-schema-draft-new]').click();
    const sql = window.document.querySelector('[data-draft-sql]').textContent;
    assert.ok(sql.includes('alter table public.content_reports add column if not exists <column> text'));
    assert.ok(sql.includes('python3 schema/build_database_map.py'), 'the draft tells you to rebuild the map');
    const column = window.document.querySelector('[data-draft="column"]');
    column.value = 'reviewed_at';
    column.dispatchEvent(new window.Event('input', { bubbles: true }));
    assert.ok(window.document.querySelector('[data-draft-sql]').textContent.includes('reviewed_at'), 'the SQL follows the form');
  });

  await t.test('an editor note is kept and shown against its column', async () => {
    const { window, root } = boot();
    await window.NC.views.schema.render(root);
    root.querySelector('[data-schema-table="content_reports"]').click();
    root.querySelector('[data-schema-note="note"]').click();
    const area = window.document.querySelector('[data-note-text]');
    area.value = 'Free text from the reporter; may contain the content being reported.';
    window.document.querySelector('[data-note-save]').click();
    const line = root.querySelector('[data-schema-column="note"] .schema-note-line');
    assert.ok(line.textContent.includes('may contain the content'), 'the note renders on the field row');
    assert.equal(window.__store['schema-notes-v2']['content_reports.note'], area.value, 'stored under the table.column key');
  });
});
