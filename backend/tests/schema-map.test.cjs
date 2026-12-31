'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');

const REPO = path.resolve(__dirname, '..', '..');
const SQL_DIR = path.join(REPO, 'backend', 'supabase', 'migrations');
const CATALOG = path.join(REPO, 'schema', 'generated', 'schema-catalog.js');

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

test('the generated database map matches the SQL without the removed CMS files', () => {
  const output = execFileSync('python3', ['schema/build_database_map.py', '--check'], { cwd: REPO, encoding: 'utf8' });
  assert.equal(output.trim(), '');
});

test('the map covers every table the migrations create', () => {
  const map = catalog();
  const created = createTableNames();
  const known = new Set(map.tables.map((entry) => entry.name));
  assert.deepEqual([...created].filter((name) => !known.has(name)), []);
  assert.equal(map.stats.columns, map.tables.reduce((sum, entry) => sum + entry.columns.length, 0));
  for (const entry of map.tables) {
    assert.ok(entry.columns.length, `${entry.name} needs fields`);
    assert.ok(entry.domain, `${entry.name} needs an area`);
    assert.ok(entry.created_in, `${entry.name} needs a source file`);
  }
});

test('the login-only dashboard leaves no stale CMS screen ownership', () => {
  const map = catalog();
  for (const entry of map.tables) {
    assert.deepEqual(entry.screens, [], `${entry.name} must not claim a removed dashboard screen`);
    assert.ok(!entry.dashboard.includes('assets/js/app.js'), `${entry.name} must not reference the removed router`);
  }
});
