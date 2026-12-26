(function (NC) {
  'use strict';

  /**
   * Database map — every table, every field, who may touch it, and the rows.
   *
   * Why this page exists: the dashboard had a screen per *feature* (blogs, comments,
   * forum, reports) but nothing that answered "what is in the database and which
   * column does each screen write?". Moderators kept asking which field holds a
   * block, whether a deleted reply is soft or hard, and what permission unlocks the
   * report queue. The answers were in the migrations, which no dashboard page shows.
   *
   * Two sources, deliberately kept apart:
   *
   *   assets/js/schema-catalog.js  — generated from backend/supabase/schema.sql and
   *                                  the numbered migrations by schema/build_database_map.py.
   *                                  Fields, types, defaults, comments, indexes, triggers,
   *                                  RLS policies, the menu-permission allow-list, and which
   *                                  dashboard file and which Kotlin file name each table.
   *   this page, at runtime        — one request per table asking for a single row, which
   *                                  is how the map gets checked against what the database
   *                                  actually answers with (and what the publishable key is
   *                                  allowed to see).
   *
   * The map is the architecture; the live probe is the evidence. A field that only
   * exists on one of the two sides is shown as drift rather than hidden.
   *
   * Nothing here can run DDL — a static site with a publishable key has no business
   * issuing ALTER TABLE. The Draft tab therefore writes the migration for you to run,
   * and says so.
   */

  const { escapeHTML, qs, qsa, readPreference, writePreference, copyText, debounce, formatDateTime } = NC.utils;

  const NOTES_KEY = 'schema-notes-v2';
  const DRAFTS_KEY = 'schema-drafts-v1';
  const TABS = [
    { id: 'fields', label: 'Fields', icon: 'fa-list-tree' },
    { id: 'relations', label: 'Relations', icon: 'fa-diagram-project' },
    { id: 'access', label: 'Access & RLS', icon: 'fa-user-lock' },
    { id: 'rows', label: 'Rows', icon: 'fa-table' },
    { id: 'draft', label: 'Draft a change', icon: 'fa-pen-ruler' }
  ];

  const live = { ran: false, running: false, tables: {} };
  const state = {
    table: null,
    token: 0,
    tab: 'fields',
    query: '',
    domain: 'all',
    onlyDrift: false,
    rows: [],
    rowsTotal: 0,
    rowsError: '',
    rowsLoading: false,
    offset: 0,
    limit: 25,
    order: '',
    filter: { column: '', op: 'eq', value: '' },
    openRow: null,
    showAllColumns: false
  };

  const catalog = () => window.NC_SCHEMA_MAP || null;

  // ------------------------------------------------------------------ model --
  function tableByName(name) {
    return catalog()?.tables.find((entry) => entry.name === name) || null;
  }

  function notes() {
    return readPreference(NOTES_KEY, {}) || {};
  }

  function saveNote(table, column, text) {
    const all = notes();
    const key = `${table}.${column}`;
    if (text) all[key] = text;
    else delete all[key];
    writePreference(NOTES_KEY, all);
  }

  function drafts() {
    return readPreference(DRAFTS_KEY, []) || [];
  }

  function saveDrafts(list) {
    writePreference(DRAFTS_KEY, list);
  }

  /** A table the dashboard may write directly, per the policies the SQL declares. */
  function writeMode(entry) {
    if (!entry) return { can: false, reason: 'unknown table' };
    if (entry.access_mode === 'managed') return { can: false, reason: 'owned by Supabase; edit it in the Supabase console, not here' };
    if (entry.access_mode === 'rpc-only') {
      const names = (entry.rpc || []).filter((r) => r.writes).map((r) => `${r.name}()`);
      return { can: false, reason: names.length ? `writes go through the RPC ${names.join(', ')} — no direct REST policy exists` : 'no REST policy in the tracked SQL: only a definer function can write it' };
    }
    if (!entry.dashboard_write?.length) return { can: false, reason: 'the dashboard holds no insert/update/delete policy on it' };
    const permission = entry.permission?.[0];
    if (permission && !NC.auth.canAccess(permission)) {
      return { can: false, reason: `needs the “${permission}” menu permission, which this role does not hold` };
    }
    return { can: true, reason: 'the RLS policies grant the dashboard write access' };
  }

  function columnWritable(entry, col) {
    if (!entry || !col) return false;
    if (col.protected || col.generated) return false;
    if (col.name === entry.primary_key) return false;
    return writeMode(entry).can;
  }

  function inputTypeFor(col) {
    const type = String(col.type || '');
    if (type.startsWith('boolean')) return 'boolean';
    if (type.startsWith('json')) return 'json';
    if (col.values?.length) return 'enum';
    if (/\[\]$/.test(type) || /^text\[\]|^uuid\[\]|^integer\[\]|^bigint\[\]/.test(type)) return 'array';
    if (/^(integer|int[248]|bigint|smallint|numeric|decimal|real|double)/.test(type)) return 'number';
    if (/^(timestamp|date|time)/.test(type)) return 'datetime';
    if (col.name === 'content' || col.name === 'body' || col.name === 'note' || type === 'jsonb' || type === 'text' && col.name.includes('meta')) return 'longtext';
    return 'text';
  }

  /** Column order in the record view: the ones an editor reads first. */
  function previewColumns(entry) {
    const cols = entry.columns.filter((col) => !['imgbb_delete_url', 'image_meta', 'inline_media'].includes(col.name));
    if (state.showAllColumns) return cols;
    const wanted = [entry.primary_key, entry.title_column, entry.status_column, 'slug', 'email', 'name', 'reason', 'content', 'note', 'question']
      .filter(Boolean);
    const picked = wanted.map((name) => cols.find((col) => col.name === name)).filter(Boolean);
    const rest = cols.filter((col) => !picked.includes(col) && !['created_at', 'updated_at'].includes(col.name)).slice(0, 4);
    const stamps = cols.filter((col) => ['created_at', 'updated_at'].includes(col.name));
    return [...new Set([...picked, ...rest, ...stamps])];
  }

  // --------------------------------------------------------------- statuses --
  function liveOf(name) {
    return live.tables[name] || null;
  }

  function statusDot(name) {
    const entry = tableByName(name);
    const info = liveOf(name);
    if (!info) return '<span class="schema-dot" title="not checked against the live database"></span>';
    if (info.status === 'ok') {
      const drift = driftOf(name);
      if (drift.missing.length || drift.extra.length) return `<span class="schema-dot is-drift" title="answers, but differs from the tracked SQL"></span>`;
      return '<span class="schema-dot is-ok" title="table answers and the fields match the SQL"></span>';
    }
    if (info.status === 'denied') {
      // RLS refusing the *current* role is normal for the moderation and access
      // tables; say which permission would open it instead of showing an error.
      const needed = (entry.permission || []).filter((key) => !NC.auth.canAccess(key));
      if (needed.length) return `<span class="schema-dot is-gated" title="readable only by a role holding ${escapeHTML(needed.join(' or '))}"></span>`;
      return `<span class="schema-dot is-denied" title="${escapeHTML(info.message || 'not readable by this role')}${entry.access_mode === 'rpc-only' ? ' — this table has no REST policy at all' : ''}"></span>`;
    }
    if (info.status === 'missing') {
      if (entry.managed) return `<span class="schema-dot is-view" title="${escapeHTML(entry.managed)} is owned by Supabase and is not exposed over the REST API, as expected"></span>`;
      return '<span class="schema-dot is-missing" title="the database has no such table (or does not expose it)"></span>';
    }
    return '<span class="schema-dot is-error" title="unreadable"></span>';
  }

  function driftOf(name) {
    const entry = tableByName(name);
    const info = liveOf(name);
    const empty = { missing: [], extra: [], unknown: !info || !info.columns?.length };
    if (!entry || !info || info.status !== 'ok' || !info.columns?.length) return empty;
    const mapped = new Set(entry.columns.map((col) => col.name));
    const seen = new Set(info.columns);
    return {
      missing: [...mapped].filter((col) => !seen.has(col)),
      extra: [...seen].filter((col) => !mapped.has(col)),
      unknown: false
    };
  }

  function hiddenValue(entry) {
    const style = entry.delete_style;
    if (!style) return null;
    if (style.kind === 'status') return (style.values || [])[0] || null;
    if (style.kind === 'timestamp') return style.column;
    return null;
  }

  /** The value that makes a row visible again, taken from the same vocabulary. */
  function visibleValue(entry) {
    const status = entry.columns.find((col) => col.name === (entry.delete_style || {}).column);
    const pool = [...(status?.values || []), ...(status?.values_observed || [])];
    const hidden = (entry.delete_style?.values || []).map((value) => value.toLowerCase());
    return pool.find((value) => /^publish(ed)?$/i.test(value))
      || pool.find((value) => !hidden.includes(String(value).toLowerCase())) || null;
  }

  function deleteChip(entry) {
    const style = entry.delete_style;
    if (!style) return [];
    if (style.kind === 'status') {
      return [`<span class="tag-chip" title="${escapeHTML(style.note)}">hidden by ${escapeHTML(style.column)} = ${escapeHTML(style.values.join(' / '))}</span>`];
    }
    if (style.kind === 'timestamp') return [`<span class="tag-chip" title="${escapeHTML(style.note)}">hidden by ${escapeHTML(style.column)}</span>`];
    return ['<span class="tag-chip tag-chip-muted" title="a delete really removes the row">hard delete</span>'];
  }

  // ------------------------------------------------------------------ shell --
  function summary() {
    const map = catalog();
    const drift = map.tables.map((entry) => driftOf(entry.name)).filter((d) => d.missing.length || d.extra.length);
    const checked = map.tables.filter((entry) => liveOf(entry.name)?.status === 'ok').length;
    const denied = map.tables.filter((entry) => liveOf(entry.name)?.status === 'denied').length;
    const missing = map.tables.filter((entry) => liveOf(entry.name)?.status === 'missing').length;
    return { map, drift, checked, denied, missing };
  }

  function metricsHtml() {
    const { map, drift, checked, denied, missing } = summary();
    const card = (value, label, tone, icon, hint) => `
      <div class="metric-card metric-${tone}">
        <span class="metric-icon"><i class="fa-duotone fa-solid ${icon}" aria-hidden="true"></i></span>
        <p class="metric-value">${value}</p>
        <p class="metric-label">${escapeHTML(label)}</p>
        ${hint ? `<p class="metric-detail">${escapeHTML(hint)}</p>` : ''}
      </div>`;
    return `<div class="metrics-grid schema-metrics">
      ${card(map.stats.tables, 'Tables', 'indigo', 'fa-table-cells', `${map.stats.columns} columns tracked`)}
      ${card(map.stats.policies, 'RLS policies', 'violet', 'fa-user-lock', `over ${Object.keys(map.permission_gateways || {}).length} menu permissions`)}
      ${card(checked || '—', 'Confirmed live', checked ? 'emerald' : 'sky', 'fa-circle-check', checked ? `${map.stats.tables - checked} not answered` : 'press Check database')}
      ${card(drift.length || '—', 'Field drift', drift.length ? 'amber' : 'emerald', 'fa-triangle-exclamation', drift.length ? 'fields differ from the SQL' : 'nothing differs')}
      ${card(missing + denied, 'Unreachable', missing + denied ? 'rose' : 'sky', 'fa-ban', `${missing} missing · ${denied} not permitted`)}
      ${card(map.stats.functions, 'RPC functions', 'fuchsia', 'fa-code', 'the only writers of some tables')}
    </div>`;
  }

  function toolbarHtml() {
    const { map } = summary();
    const domains = ['all', ...map.domains.map((d) => d.id)];
    return `
      <div class="list-toolbar schema-toolbar">
        <label class="search-field">
          <i class="fa-regular fa-magnifying-glass" aria-hidden="true"></i>
          <input type="search" class="form-input" data-schema-search placeholder="Table, column, or comment…" value="${escapeHTML(state.query)}" aria-label="Search the database map">
        </label>
        <div class="segmented-control" role="group" aria-label="Filter by area">
          ${domains.map((id) => `
            <button type="button" class="${state.domain === id ? 'is-active' : ''}" data-schema-domain="${escapeHTML(id)}">
              ${id === 'all' ? 'All areas' : escapeHTML(map.domains.find((d) => d.id === id).label)}
            </button>`).join('')}
        </div>
        <label class="toolbar-check">
          <input type="checkbox" class="simple-checkbox" data-schema-drift ${state.onlyDrift ? 'checked' : ''}>
          <span>Drift only</span>
        </label>
        <span class="toolbar-spacer"></span>
        <button type="button" class="btn btn-secondary btn-sm" data-schema-probe ${live.running ? 'disabled' : ''}>
          <i class="fa-regular ${live.running ? 'fa-spinner fa-spin' : 'fa-satellite-dish'}" aria-hidden="true"></i>
          ${live.ran ? 'Check database again' : 'Check database'}
        </button>
        <button type="button" class="btn btn-ghost btn-sm" data-schema-export>
          <i class="fa-regular fa-file-code" aria-hidden="true"></i>Export map
        </button>
      </div>
      <p class="schema-source-note">
        <i class="fa-regular fa-circle-info" aria-hidden="true"></i>
        Fields, policies and permissions are generated from <code>${escapeHTML((map.sources || []).length)} SQL files</code>
        (<code>backend/supabase/schema.sql</code> + the numbered migrations) by
        <code>${escapeHTML(map.generator)}</code>. Rebuild it after a migration and the Pages workflow refuses to
        deploy a stale copy. Compiled from SQL revision <code>${escapeHTML(map.revision || 'unknown')}</code>.
      </p>`;
  }

  // ------------------------------------------------------------- index list --
  function matches(entry) {
    const query = state.query.trim().toLowerCase();
    if (state.domain !== 'all' && entry.domain !== state.domain) return false;
    if (state.onlyDrift) {
      const drift = driftOf(entry.name);
      if (!drift.missing.length && !drift.extra.length) return false;
    }
    if (!query) return true;
    if (entry.name.includes(query) || entry.label.toLowerCase().includes(query)) return true;
    if ((entry.purpose || '').toLowerCase().includes(query)) return true;
    return entry.columns.some((col) => col.name.includes(query) || (col.doc || '').toLowerCase().includes(query));
  }

  function indexHtml() {
    const map = catalog();
    const groups = map.domains
      .map((domain) => ({ domain, entries: map.tables.filter((entry) => entry.domain === domain.id && matches(entry)) }))
      .filter((group) => group.entries.length);
    const views = map.views.filter((view) => matches({ name: view.name, label: view.name, purpose: view.doc, columns: (view.columns || []).map((name) => ({ name })) })
      && (state.domain === 'all' || view.domain === state.domain));
    if (!groups.length && !views.length) {
      return NC.components.emptyState({
        icon: 'fa-magnifying-glass',
        title: 'No table matches that',
        description: state.query ? `Nothing in ${map.stats.tables} tables mentions “${state.query}”.` : 'Clear the filters to see the whole map.'
      });
    }
    return groups.map((group) => `
      <section class="schema-group">
        <h3 class="section-mini-title">
          <i class="fa-duotone fa-solid ${group.domain.icon}" aria-hidden="true"></i>${escapeHTML(group.domain.label)}
          <span class="schema-group-count">${group.entries.length}</span>
        </h3>
        <p class="schema-group-note">${escapeHTML(group.domain.description)}</p>
        ${group.entries.map((entry) => {
          const write = writeMode(entry);
          return `
            <button type="button" class="schema-item ${state.table === entry.name ? 'is-active' : ''}" data-schema-table="${escapeHTML(entry.name)}">
              ${statusDot(entry.name)}
              <span class="schema-item-main">
                <span class="schema-item-name">${escapeHTML(entry.name)}</span>
                <span class="schema-item-meta">
                  ${entry.column_count} fields · ${entry.policies.length} ${entry.policies.length === 1 ? 'policy' : 'policies'}
                  ${entry.permission?.length ? ` · ${escapeHTML(entry.permission.join(' / '))}` : ''}
                  ${!write.can ? ' · read-only' : ''}
                </span>
              </span>
              <span class="schema-item-cols">${escapeHTML(entry.columns.slice(0, 3).map((col) => col.name).join(' · '))}${entry.columns.length > 3 ? ' …' : ''}</span>
            </button>`;
        }).join('')}
      </section>`).join('') + (views.length ? `
      <section class="schema-group">
        <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-eye" aria-hidden="true"></i>Views<span class="schema-group-count">${views.length}</span></h3>
        ${views.map((view) => `
          <button type="button" class="schema-item is-view ${state.table === view.name ? 'is-active' : ''}" data-schema-view="${escapeHTML(view.name)}">
            <span class="schema-dot is-view" title="a view, not a table"></span>
            <span class="schema-item-main">
              <span class="schema-item-name">${escapeHTML(view.name)}</span>
              <span class="schema-item-meta">reads ${escapeHTML((view.reads || []).join(', ') || 'functions')}</span>
            </span>
          </button>`).join('')}
      </section>` : '');
  }

  // ------------------------------------------------------------------ detail --
  function detailHeader(entry) {
    const write = writeMode(entry);
    const chips = [
      `<span class="tag-chip">${entry.column_count} fields</span>`,
      entry.rls ? '<span class="tag-chip">row level security on</span>' : '<span class="tag-chip">no RLS flag in the SQL</span>',
      ...((entry.permission || []).map((perm) => `<span class="permission-chip">${escapeHTML(perm)}</span>`)),
      ...deleteChip(entry),
      ...(entry.screens?.length
        ? entry.screens.map((route) => `<a class="tag-chip" href="#/${escapeHTML(route)}">screen: ${escapeHTML(route)}</a>`)
        : ['<span class="tag-chip tag-chip-muted">no dashboard screen yet</span>']),
      ...(entry.dashboard?.length ? entry.dashboard.slice(0, 3).map((file) => `<span class="tag-chip tag-chip-muted">${escapeHTML(file.replace('assets/js/', ''))}</span>`) : []),
      ...(entry.app?.length ? [`<span class="tag-chip tag-chip-muted">app: ${entry.app.length} file${entry.app.length > 1 ? 's' : ''}</span>`] : [])
    ];
    const info = liveOf(entry.name);
    const liveLine = info
      ? `<p class="schema-live">
          ${statusDot(entry.name)}
          <span>${info.status === 'ok'
            ? `${info.rows ? 'columns read from a live row' : 'table answers but holds no rows'} · ${info.count == null ? 'row count not readable' : `${NC.utils.number(info.count)} row${info.count === 1 ? '' : 's'}`}`
            : escapeHTML(info.message || info.status)}</span>
        </p>`
      : '';
    return `
      <div class="surface-header">
        <div class="min-w-0">
          <p class="eyebrow">${escapeHTML(catalog().domains.find((d) => d.id === entry.domain)?.label || entry.domain)} · created by ${escapeHTML(entry.created_in)}</p>
          <h2 class="section-title">${escapeHTML(entry.name)}</h2>
          <p class="schema-purpose">${escapeHTML(entry.purpose || '')}</p>
          <div class="permission-chip-list">${chips.join('')}</div>
          ${liveLine}
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost btn-sm" href="https://github.com/sisir-sinha/ningshingche/blob/main/backend/supabase/migrations/${encodeURIComponent(entry.created_in)}"
             target="_blank" rel="noopener noreferrer"><i class="fa-regular fa-file-code" aria-hidden="true"></i>Migration</a>
          <button type="button" class="btn btn-secondary btn-sm" data-schema-copy-table><i class="fa-regular fa-copy" aria-hidden="true"></i>Copy as JSON</button>
        </div>
      </div>
      <div class="segmented-control schema-tabs" role="tablist">
        ${TABS.map((tab) => `<button type="button" role="tab" aria-selected="${state.tab === tab.id}" class="${state.tab === tab.id ? 'is-active' : ''}" data-schema-tab="${tab.id}">
          <i class="fa-duotone fa-solid ${tab.icon}" aria-hidden="true"></i>${tab.label}</button>`).join('')}
      </div>`;
  }

  function fieldsHtml(entry) {
    const stored = notes();
    const rows = entry.columns.map((col) => {
      const kind = col.kind;
      const note = stored[`${entry.name}.${col.name}`] || '';
      const input = inputTypeFor(col);
      return `
        <tr class="schema-field ${col.protected ? 'is-protected' : ''}" data-schema-column="${escapeHTML(col.name)}">
          <td>
            <button type="button" class="schema-col-name" data-schema-focus="${escapeHTML(col.name)}" title="Filter the rows by this column">${escapeHTML(col.name)}</button>
            <div class="schema-col-badges">
              ${col.pk ? '<span class="schema-badge is-key">primary key</span>' : ''}
              ${col.fk ? `<a class="schema-badge is-fk" href="#" data-schema-jump="${escapeHTML(col.fk.split('.')[0])}">→ ${escapeHTML(col.fk)}</a>` : ''}
              ${col.generated ? '<span class="schema-badge is-generated">generated</span>' : ''}
              ${col.unique ? '<span class="schema-badge is-unique">unique</span>' : ''}
              ${col.protected && !col.pk ? '<span class="schema-badge is-locked">set by the database</span>' : ''}
            </div>
          </td>
          <td><code class="schema-type">${escapeHTML(col.type)}</code>${input === 'enum' ? '' : ''}</td>
          <td>${col.notnull ? '<span class="schema-null is-required">required</span>' : '<span class="schema-null">nullable</span>'}</td>
          <td class="schema-default">${col.default ? `<code>${escapeHTML(col.default)}</code>` : col.generated ? `<code title="computed">${escapeHTML(col.generated.slice(0, 40))}</code>` : '<span class="text-faint">—</span>'}</td>
          <td>
            ${col.values?.length ? `<div class="schema-values">${col.values.map((value) => `<span class="tag-chip">${escapeHTML(value)}</span>`).join('')}</div>` : ''}
            ${!col.values?.length && col.values_observed?.length ? `<div class="schema-values">${col.values_observed.map((value) => `<span class="tag-chip is-observed" title="assigned in code; the database does not enforce this list">${escapeHTML(value)}</span>`).join('')}</div>` : ''}
            ${col.doc ? `<p class="schema-doc">${escapeHTML(col.doc)}</p>` : ''}
            ${note ? `<p class="schema-note-line"><i class="fa-regular fa-pen-nib" aria-hidden="true"></i>${escapeHTML(note)}</p>` : ''}
          </td>
          <td class="schema-actions">
            <button type="button" class="row-action" data-schema-note="${escapeHTML(col.name)}" title="Add a note for editors" aria-label="Note for ${escapeHTML(col.name)}"><i class="fa-regular fa-note" aria-hidden="true"></i></button>
            <button type="button" class="row-action" data-schema-draft="${escapeHTML(col.name)}" title="Draft a schema change for this field" aria-label="Draft change for ${escapeHTML(col.name)}"><i class="fa-regular fa-pen-ruler" aria-hidden="true"></i></button>
          </td>
        </tr>`;
    }).join('');
    const missing = driftOf(entry.name);
    return `
      ${!missing.unknown && (missing.missing.length || missing.extra.length) ? NC.components.notice(
        `The live table and the tracked SQL disagree: ${missing.missing.length ? `in the SQL but not answered by the database — ${missing.missing.join(', ')}. ` : ''}${missing.extra.length ? `answered by the database but not in the SQL — ${missing.extra.join(', ')}.` : ''}`,
        'warning') : ''}
      ${NC.components.tableShell({
        head: `<tr><th>Column</th><th>Type</th><th>Null</th><th>Default</th><th>Meaning</th><th></th></tr>`,
        body: rows,
        caption: `Fields of ${entry.name}`,
        minWidth: '900px'
      })}
      <p class="schema-footnote">
        <i class="fa-regular fa-lock" aria-hidden="true"></i>
        Types and defaults cannot be edited from a browser: they belong to the database. Use
        <em>Draft a change</em> to produce the SQL, run it in the Supabase editor, then rebuild the map.
        ${entry.triggers?.length ? `This table also has ${entry.triggers.length} trigger${entry.triggers.length > 1 ? 's' : ''}: ${entry.triggers.map((t) => `${t.name} (${t.when || 'after'} ${t.function ? `→ ${t.function}()` : ''})`).join(', ')}.` : ''}
        ${entry.indexes?.length ? ` ${entry.indexes.length} index${entry.indexes.length > 1 ? 'es' : ''}: ${entry.indexes.map((i) => i.name).join(', ')}.` : ''}
      </p>`;
  }

  function relationsHtml(entry) {
    const outgoing = entry.columns.filter((col) => col.fk);
    const incoming = entry.referenced_by || [];
    const views = catalog().views.filter((view) => (view.reads || []).includes(entry.name));
    const functions = entry.rpc || [];
    const cell = (list, render, emptyText) => list.length
      ? list.map(render).join('')
      : `<p class="text-faint">${escapeHTML(emptyText)}</p>`;
    return `
      <div class="schema-relations">
        <section class="schema-relation-block">
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-arrow-up-right" aria-hidden="true"></i>Points at</h3>
          ${cell(outgoing, (col) => `
            <a class="schema-relation" href="#" data-schema-jump="${escapeHTML(col.fk.split('.')[0])}">
              <code>${escapeHTML(col.name)}</code>
              <span>→</span>
              <code>${escapeHTML(col.fk)}</code>
            </a>`, 'No foreign keys: this table stands on its own.')}
        </section>
        <section class="schema-relation-block">
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-arrow-down-left" aria-hidden="true"></i>Referenced by</h3>
          ${cell(incoming, (ref) => {
            const [table] = ref.split('.');
            return `<a class="schema-relation" href="#" data-schema-jump="${escapeHTML(table)}"><code>${escapeHTML(ref)}</code><span>→</span><code>${escapeHTML(entry.name)}.id</code></a>`;
          }, 'Nothing in the tracked SQL points here, so deleting a row cannot break a foreign key.')}
        </section>
        <section class="schema-relation-block">
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-eye" aria-hidden="true"></i>Read through views</h3>
          ${cell(views, (view) => `
            <div class="schema-relation">
              <code>${escapeHTML(view.name)}</code>
              <span class="schema-relation-note">${escapeHTML(view.doc || `reads ${(view.reads || []).join(', ')}`)}</span>
            </div>`, 'No view in the migrations selects from this table.')}
        </section>
        <section class="schema-relation-block">
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-code" aria-hidden="true"></i>Functions that touch it</h3>
          <p class="schema-relation-hint">A star marks a function whose body writes the table. These are the only paths into the ${entry.access_mode === 'rpc-only' ? 'table' : 'private parts of the table'} when no REST policy allows the write.</p>
          ${cell(functions, (fn) => `
            <div class="schema-relation">
              <code>${escapeHTML(fn.name)}(${escapeHTML((fn.args || '').split(',').map((a) => a.trim().split(' ').pop()).join(', '))})</code>
              <span class="schema-relation-note">${fn.writes ? '<strong>writes</strong> · ' : ''}${escapeHTML(fn.security)} · ${escapeHTML(fn.source)}</span>
            </div>`, 'No function in the tracked SQL references this table.')}
        </section>
        ${entry.app?.length ? `
        <section class="schema-relation-block">
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-mobile-screen" aria-hidden="true"></i>Named in the app</h3>
          ${entry.app.map((file) => `<p class="schema-file-line"><code>${escapeHTML(file)}</code></p>`).join('')}
        </section>` : ''}
        ${entry.dashboard?.length ? `
        <section class="schema-relation-block">
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-display" aria-hidden="true"></i>Named in the dashboard</h3>
          ${entry.dashboard.map((file) => `<p class="schema-file-line"><code>${escapeHTML(file)}</code></p>`).join('')}
        </section>` : ''}
      </div>`;
  }

  function accessHtml(entry) {
    const write = writeMode(entry);
    const grants = entry.grants || [];
    return `
      ${entry.permission?.some((key) => (catalog().ungratable_permissions || []).includes(key))
        ? NC.components.notice(
          `${entry.name} is gated on “${entry.permission.filter((key) => catalog().ungratable_permissions.includes(key)).join('”, “')}”, which the allow-list does not contain. No role can be given it, so this table cannot be edited from the dashboard until the key is added to dashboard_valid_permissions() — and a menu for it, since Users & Roles only offers keys the sidebar has.`,
          'danger') : ''}
      ${NC.components.notice(
        write.can
          ? `The dashboard may write this table (${entry.dashboard_write.join(', ')}${entry.permission?.length ? `, while the role holds “${entry.permission[0]}”` : ''}). Editing a row below sends one PATCH per save; it does not wait for anything else.`
          : `Editing is read-only here: ${write.reason}.`,
        write.can ? 'success' : 'muted')}
      ${entry.policies.length ? NC.components.tableShell({
        head: '<tr><th>Policy</th><th>Allows</th><th>Roles</th><th>Menu permission</th><th>Condition</th></tr>',
        body: entry.policies.map((policy) => `
          <tr>
            <td><code class="schema-policy-name">${escapeHTML(policy.name)}</code>${policy.dynamic ? ' <span class="schema-badge is-generated">built by a migration loop</span>' : ''}</td>
            <td><span class="schema-badge is-key">${escapeHTML(policy.command || 'all')}</span></td>
            <td>${(policy.roles || []).map((role) => `<span class="tag-chip">${escapeHTML(role)}</span>`).join(' ') || '—'}</td>
            <td>${(policy.permission || []).map((perm) => `<span class="permission-chip">${escapeHTML(perm)}</span>`).join(' ') || '<span class="text-faint">none</span>'}</td>
            <td class="schema-condition">
              ${policy.using ? `<code>using (${escapeHTML(policy.using)})</code>` : ''}
              ${policy.check ? `<code>with check (${escapeHTML(policy.check)})</code>` : ''}
              ${policy.guard ? `<span class="schema-relation-note">only when: ${escapeHTML(policy.guard)}</span>` : ''}
            </td>
          </tr>`).join(''),
        minWidth: '1000px'
      }) : `<p class="schema-doc">${escapeHTML(entry.purpose || '')}</p>`}
      ${grants.length ? `
        <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-key" aria-hidden="true"></i>Explicit grants</h3>
        <div class="permission-chip-list">
          ${grants.map((grant) => `<span class="tag-chip">${escapeHTML(grant.grantee)} · ${escapeHTML(grant.privilege)} · ${escapeHTML(grant.source)}</span>`).join('')}
        </div>` : ''}
      ${entry.buckets?.length ? `
        <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-folder" aria-hidden="true"></i>Storage buckets declared in the SQL</h3>
        ${entry.buckets.map((bucket) => `
          <div class="schema-bucket">
            <code>${escapeHTML(bucket.id)}</code>
            <span>${bucket.public ? 'public read' : 'private'}${bucket.file_size_limit ? ` · up to ${NC.utils.bytes(bucket.file_size_limit)}` : ''}</span>
            <p class="schema-relation-note">${escapeHTML((bucket.mime || []).join(', ') || 'no mime restriction recorded')}</p>
          </div>`).join('')}` : ''}
      <p class="schema-footnote">
        A role sees a row only if some policy grants it. Where the map says “menu permission”, the
        Users &amp; Roles page is what turns that key on; a key that is not in
        <code>dashboard_valid_permissions()</code> cannot be granted at all.
        ${catalog().ungratable_permissions?.length ? `<strong class="schema-defect">Defect: a policy here asks for ${escapeHTML(catalog().ungratable_permissions.join(', '))}, which <code>dashboard_valid_permissions()</code> does not contain — no role can ever be granted it, so this table is unreachable from the dashboard.</strong>` : 'Every permission key used by a policy here is in the allow-list.'}
      </p>`;
  }

  // -------------------------------------------------------------------- rows --
  function rowsControlsHtml(entry) {
    const editable = entry.columns.filter((col) => !col.generated);
    return `
      <div class="schema-row-tools">
        <label class="field">
          <span class="field-label">Filter</span>
          <select class="form-select" data-schema-filter-column>
            <option value="">— none —</option>
            ${editable.map((col) => `<option value="${escapeHTML(col.name)}" ${state.filter.column === col.name ? 'selected' : ''}>${escapeHTML(col.name)}</option>`).join('')}
          </select>
        </label>
        <label class="field">
          <span class="field-label">Operator</span>
          <select class="form-select" data-schema-filter-op>
            ${[['eq', 'equals'], ['like', 'contains (like)'], ['gt', 'greater than'], ['lt', 'less than'], ['is', 'is']].map(([op, label]) => `<option value="${op}" ${state.filter.op === op ? 'selected' : ''}>${label}</option>`).join('')}
          </select>
        </label>
        <label class="field schema-filter-value">
          <span class="field-label">Value</span>
          <input class="form-input" data-schema-filter-value value="${escapeHTML(state.filter.value)}" placeholder="${escapeHTML(state.filter.column || 'value')}">
        </label>
        <label class="field">
          <span class="field-label">Order</span>
          <select class="form-select" data-schema-order>
            <option value="">default</option>
            ${entry.columns.map((col) => `<option value="${escapeHTML(col.name)}" ${state.order === col.name ? 'selected' : ''}>${escapeHTML(col.name)} desc</option>`).join('')}
          </select>
        </label>
        <div class="schema-row-tools-buttons">
          <label class="toolbar-check"><input type="checkbox" class="simple-checkbox" data-schema-all-columns ${state.showAllColumns ? 'checked' : ''}><span>All columns</span></label>
          ${writeMode(entry).can ? '<button type="button" class="btn btn-secondary btn-sm" data-schema-new><i class="fa-regular fa-plus" aria-hidden="true"></i>New row</button>' : ''}
        </div>
      </div>
      ${(() => {
        // Say why there is no Save button before the editor does, and keep saying
        // it after an empty or refused result — that is the question editors ask.
        const write = writeMode(entry);
        return write.can ? '' : NC.components.notice(
          `${entry.name} is read-only here: ${write.reason}. What follows is what the database answers with, not something this page can change.`,
          'muted');
      })()}`;
  }

  function cellText(value, col) {
    if (value === null || value === undefined) return '<span class="text-faint">null</span>';
    if (typeof value === 'boolean') return value ? 'true' : 'false';
    if (typeof value === 'object') return `<code>${escapeHTML(JSON.stringify(value).slice(0, 80))}${JSON.stringify(value).length > 80 ? '…' : ''}</code>`;
    const text = String(value);
    return escapeHTML(text.length > 90 ? `${text.slice(0, 90)}…` : text);
  }

  function rowsHtml(entry) {
    if (state.rowsLoading) return NC.components.skeleton(6, Math.min(6, previewColumns(entry).length));
    if (state.rowsError) return NC.components.errorState({ message: state.rowsError }, { title: 'This table did not answer', retry: true, message: state.rowsError });
    if (!state.rows.length) {
      return NC.components.emptyState({
        icon: 'fa-table',
        title: 'No rows returned',
        description: liveOf(entry.name)?.status === 'denied'
          ? 'Row level security refuses this role. The map above says which permission would unlock it.'
          : 'Either the table is empty or the filter removed every row.'
      });
    }
    const columns = previewColumns(entry);
    const body = state.rows.map((row) => {
      const key = rowKey(entry, row);
      const open = state.openRow === key;
      return `
        <tr class="schema-row ${open ? 'is-open' : ''}" data-schema-row="${escapeHTML(key)}">
          ${columns.map((col) => `<td class="${col.name === entry.primary_key ? 'is-key' : ''}">${cellText(row[col.name], col)}</td>`).join('')}
          <td class="schema-actions"><button type="button" class="row-action" data-schema-open="${escapeHTML(key)}" aria-label="Inspect row"><i class="fa-regular ${open ? 'fa-xmark' : 'fa-pen-to-square'}" aria-hidden="true"></i></button></td>
        </tr>
        ${open ? `<tr class="schema-editor-row"><td colspan="${columns.length + 1}">${editorHtml(entry, row)}</td></tr>` : ''}`;
    }).join('');
    const pages = Math.floor(state.rowsTotal / state.limit);
    const write = writeMode(entry);
    return `
      ${NC.components.tableShell({
        head: `<tr>${columns.map((col) => `<th>${escapeHTML(col.name)}<span class="schema-th-type">${escapeHTML(col.type)}</span></th>`).join('')}<th></th></tr>`,
        body,
        minWidth: `${Math.max(760, columns.length * 160)}px`
      })}
      <div class="schema-pager">
        <button type="button" class="btn btn-ghost btn-sm" data-schema-prev ${state.offset <= 0 ? 'disabled' : ''}><i class="fa-regular fa-chevron-left" aria-hidden="true"></i>Previous</button>
        <span class="schema-pager-info">rows ${state.offset + 1}–${Math.min(state.offset + state.limit, state.rowsTotal)}${state.rowsTotal ? ` of ${NC.utils.number(state.rowsTotal)}` : ''}</span>
        <button type="button" class="btn btn-ghost btn-sm" data-schema-next ${(pages + 1) * state.limit <= state.rowsTotal ? '' : 'disabled'}>Next<i class="fa-regular fa-chevron-right" aria-hidden="true"></i></button>
      </div>`;
  }

  function rowKey(entry, row) {
    const pk = entry.primary_key;
    return pk && row[pk] !== undefined ? String(row[pk]) : JSON.stringify(row).slice(0, 60);
  }

  function editorHtml(entry, row) {
    const write = writeMode(entry);
    const fields = entry.columns.filter((col) => !col.generated);
    return `
      <form class="schema-editor" data-schema-editor="${escapeHTML(rowKey(entry, row))}">
        ${fields.map((col) => {
          const value = row[col.name];
          const editable = columnWritable(entry, col) && write.can;
          const type = inputTypeFor(col);
          const shown = value === null || value === undefined ? '' : (typeof value === 'object' ? JSON.stringify(value, null, 1) : String(value));
          const label = `<span class="field-label">${escapeHTML(col.name)} <code class="schema-type">${escapeHTML(col.type)}</code>${col.notnull ? ' <em title="required">*</em>' : ''}</span>`;
          if (!editable) {
            return `<label class="field is-readonly">${label}<textarea class="form-textarea schema-readonly" rows="${type === 'longtext' || type === 'json' ? 3 : 1}" readonly>${escapeHTML(shown)}</textarea><span class="field-hint">${escapeHTML(col.pk || col.name === entry.primary_key ? 'identity — the row is addressed by this value' : col.protected ? 'owned by the database or a trigger' : 'not writable by the dashboard')}</span></label>`;
          }
          if (type === 'boolean') {
            return `<label class="field">${label}<select class="form-select" data-field="${escapeHTML(col.name)}"><option value="true" ${value ? 'selected' : ''}>true</option><option value="false" ${value === false ? 'selected' : ''}>false</option>${value === null ? '<option value="" selected>null</option>' : ''}</select></label>`;
          }
          if (type === 'enum') {
            return `<label class="field">${label}<select class="form-select" data-field="${escapeHTML(col.name)}">${col.values.map((option) => `<option ${option === value ? 'selected' : ''}>${escapeHTML(option)}</option>`).join('')}</select></label>`;
          }
          if (type === 'json' || type === 'longtext' || type === 'array') {
            return `<label class="field">${label}<textarea class="form-textarea ${type === 'json' ? 'is-json' : ''}" data-field="${escapeHTML(col.name)}" rows="${type === 'longtext' ? 5 : 3}" ${col.name === entry.title_column ? '' : 'spellcheck="false"'}>${escapeHTML(shown)}</textarea>${type === 'json' ? '<span class="field-hint">JSON; validated before saving</span>' : type === 'array' ? '<span class="field-hint">comma-separated; sent as a Postgres array</span>' : ''}</label>`;
          }
          return `<label class="field">${label}<input class="form-input" type="${type === 'number' ? 'number' : type === 'datetime' ? 'datetime-local' : 'text'}" data-field="${escapeHTML(col.name)}" value="${escapeHTML(shown)}"></label>`;
        }).join('')}
        <div class="schema-editor-actions">
          <button type="submit" class="btn btn-primary btn-sm" ${write.can ? '' : 'disabled'}><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i>Save row</button>
          ${entry.delete_style?.kind === 'status' ? `<button type="button" class="btn btn-secondary btn-sm" data-schema-soft-delete ${write.can ? '' : 'disabled'}><i class="fa-regular fa-eye-slash" aria-hidden="true"></i>Hide (${escapeHTML(entry.delete_style.column)} = ${escapeHTML(hiddenValue(entry))})</button>` : ''}
          ${entry.delete_style?.kind === 'timestamp' ? `<button type="button" class="btn btn-secondary btn-sm" data-schema-soft-delete ${write.can ? '' : 'disabled'}><i class="fa-regular fa-eye-slash" aria-hidden="true"></i>Set ${escapeHTML(entry.delete_style.column)}</button>` : ''}
          ${write.can && entry.delete_style ? `<button type="button" class="btn btn-secondary btn-sm" data-schema-restore><i class="fa-regular fa-clock-rotate-left" aria-hidden="true"></i>Make visible (${escapeHTML(visibleValue(entry) || 'null')})</button>` : ''}
          <button type="button" class="btn btn-secondary btn-sm" data-schema-copy-row><i class="fa-regular fa-copy" aria-hidden="true"></i>Copy JSON</button>
          ${write.can && entry.dashboard_write.includes('delete') ? `<button type="button" class="btn btn-danger btn-sm" data-schema-delete><i class="fa-regular fa-trash" aria-hidden="true"></i>Delete row</button>` : ''}
        </div>
      </form>`;
  }

  async function loadRows(entry) {
    const token = state.token;
    const stale = () => token !== state.token || state.table !== entry.name;
    state.rowsLoading = true;
    state.rowsError = '';
    state.openRow = null;
    renderDetail(entry);
    const options = { limit: state.limit, offset: state.offset, count: true };
    if (state.order) options.order = `${state.order}.desc`;
    if (state.filter.column && state.filter.value !== '') {
      options.filters = { [state.filter.column]: state.filter.op === 'like' ? `*${state.filter.value}*` : state.filter.value };
    }
    try {
      const result = await NC.api.list(entry.name, options);
      if (stale()) return;
      state.rows = result.data;
      state.rowsTotal = result.hasExactCount ? result.count : result.data.length;
      live.tables[entry.name] = {
        ...(live.tables[entry.name] || {}),
        status: 'ok',
        columns: result.data.length ? Object.keys(result.data[0]) : (live.tables[entry.name]?.columns || []),
        count: result.hasExactCount ? result.count : null,
        rows: true
      };
    } catch (error) {
      if (stale()) return;
      state.rows = [];
      state.rowsTotal = 0;
      state.rowsError = NC.api.userMessage(error, `This role cannot read ${entry.name}.`);
      live.tables[entry.name] = { ...(live.tables[entry.name] || {}), status: classify(error), message: error.message };
    }
    if (stale()) return;
    state.rowsLoading = false;
    renderDetail(entry);
  }

  function classify(error) {
    // ApiError carries isSchemaMissing; a bare Error from a stubbed fetch may only
    // have the status and text, and the map should still say "no such table".
    const text = `${error?.message || ''} ${error?.details || ''}`;
    if (error?.isSchemaMissing || (error?.status === 404 && /schema cache|could not find the table/i.test(text))) return 'missing';
    if (error?.status === 401 || error?.status === 403 || error?.code === '42501' || error?.code === 'PGRST301') return 'denied';
    return 'error';
  }

  async function saveRow(entry, row, form) {
    const payload = {};
    const fields = qsa('[data-field]', form);
    for (const field of fields) {
      const col = entry.columns.find((entry2) => entry2.name === field.dataset.field);
      let value = field.value;
      if (value === '' && !col.notnull) { payload[col.name] = null; continue; }
      if (inputTypeFor(col) === 'json' && value) {
        try { JSON.parse(value); } catch { NC.components.toast(`${col.name} is not valid JSON.`, 'error'); field.focus(); return; }
      }
      if (inputTypeFor(col) === 'array') value = value.split(',').map((item) => item.trim()).filter(Boolean);
      if (col.type.startsWith('boolean')) value = value === 'true';
      payload[col.name] = value;
    }
    const pk = entry.primary_key;
    const params = new URLSearchParams({ [pk]: `eq.${row[pk]}` });
    try {
      await NC.api.request(`${NC_CONFIG.supabase.url}${NC_CONFIG.supabase.restPath}/${entry.name}?${params}`, {
        method: 'PATCH',
        headers: { Prefer: 'return=representation' },
        body: JSON.stringify(payload)
      });
      NC.components.toast(`${entry.name} row saved.`, 'success', { title: 'Written to the database' });
      await loadRows(entry);
      renderIndexOnly();
    } catch (error) {
      NC.components.toast(NC.api.userMessage(error), 'error', { title: 'The save failed' });
    }
  }

  async function patchColumn(entry, row, values) {
    const pk = entry.primary_key;
    const params = new URLSearchParams({ [pk]: `eq.${row[pk]}` });
    await NC.api.request(`${NC_CONFIG.supabase.url}${NC_CONFIG.supabase.restPath}/${entry.name}?${params}`, {
      method: 'PATCH',
      headers: { Prefer: 'return=representation' },
      body: JSON.stringify(values)
    });
  }

  /** Refresh just the sidebar dots after a write, without touching the editor. */
  function renderIndexOnly() {
    const host = qs('.schema-index', state.container);
    if (host) host.innerHTML = indexHtml();
    qsa('[data-schema-table]', host).forEach((button) => button.addEventListener('click', () => selectTable(button.dataset.schemaTable)));
    qsa('[data-schema-view]', host).forEach((button) => button.addEventListener('click', () => selectTable(button.dataset.schemaView)));
  }

  // ------------------------------------------------------------------- probe --
  async function probe() {
    const map = catalog();
    live.running = true;
    render();
    const queue = map.tables.slice();
    const workers = Array.from({ length: 4 }, async () => {
      while (queue.length) {
        const entry = queue.shift();
        try {
          const result = await NC.api.list(entry.name, { limit: 1, count: true });
          live.tables[entry.name] = {
            status: 'ok',
            columns: result.data.length ? Object.keys(result.data[0]) : [],
            count: result.hasExactCount ? result.count : null,
            rows: result.data.length > 0
          };
        } catch (error) {
          live.tables[entry.name] = { status: classify(error), message: error.message, columns: [], count: null, rows: false };
        }
      }
    });
    await Promise.all(workers);
    live.running = false;
    live.ran = true;
    render();
    const { drift, missing, denied } = summary();
    NC.components.toast(
      `${map.stats.tables - missing - denied} of ${map.stats.tables} tables answered`
      + (drift.length ? `, ${drift.length} differ from the tracked SQL` : ', fields match the tracked SQL'),
      drift.length || missing + denied ? 'warning' : 'success',
      { title: 'Database check', duration: 9000 }
    );
  }

  // ------------------------------------------------------------------ drafts --
  function draftSql(entry, col) {
    // A draft is stored as { column, type, … } while a real field is { name, type, … }.
    const target = entry ? `public.${entry.name}` : 'public.<table>';
    const name = col?.name || col?.column || '<column>';
    const type = col?.type || 'text';
    const lines = [
      `-- Drafted in the dashboard's Database map on ${new Date().toISOString().slice(0, 10)}.`,
      `-- Run this in the Supabase SQL editor, then save it as`,
      `--   backend/supabase/migrations/0XX_<reason>.sql`,
      `-- and rebuild the map:  python3 schema/build_database_map.py`,
      ``,
      `alter table ${target} add column if not exists ${name} ${type}${col?.notnull ? ` not null default ${col.default || "''"}` : ''};`
    ];
    if (col?.doc) lines.push(`comment on column ${target}.${name} is '${String(col.doc).replace(/'/g, "''")}';`);
    if (entry?.access_mode === 'rpc-only') {
      lines.push('', `-- This table has no REST policies: a definer function owns it.`,
        `-- Grant execute on that function, or add a policy here, or the new field`,
        `-- will not be reachable from the dashboard.`);
    } else if (entry && !entry.dashboard_write?.length) {
      lines.push('', `-- No dashboard policy writes ${entry.name}; if readers need this field,`,
        `-- add it to the function that selects the row, not to a new policy.`);
    }
    return lines.join('\n');
  }

  function openDraftModal(entry, column) {
    const existing = column ? entry.columns.find((col) => col.name === column) : null;
    const draft = {
      table: entry.name,
      column: existing?.name || '',
      type: existing?.type || 'text',
      notnull: Boolean(existing?.notnull),
      default: existing?.default || '',
      doc: notes()[`${entry.name}.${existing?.name}`] || existing?.doc || ''
    };
    const render = (values) => NC.components.tableShell
      ? `<div class="schema-draft-form">
          <label class="field"><span class="field-label">Column</span><input class="form-input" data-draft="column" value="${escapeHTML(values.column)}" placeholder="reviewed_at"></label>
          <label class="field"><span class="field-label">Type</span><input class="form-input" data-draft="type" value="${escapeHTML(values.type)}" placeholder="timestamptz"></label>
          <label class="field"><span class="field-label">Default</span><input class="form-input" data-draft="default" value="${escapeHTML(values.default || '')}" placeholder="'' or now()"></label>
          <label class="field"><span class="field-label">Meaning</span><input class="form-input" data-draft="doc" value="${escapeHTML(values.doc || '')}" placeholder="what this field holds"></label>
          <label class="field"><span class="field-label">Required</span><select class="form-select" data-draft="notnull"><option value="0" ${values.notnull ? '' : 'selected'}>nullable</option><option value="1" ${values.notnull ? 'selected' : ''}>not null</option></select></label>
        </div>
        <pre class="schema-sql" data-draft-sql>${escapeHTML(draftSql(entry, values))}</pre>` : '';
    const modal = NC.components.openModal({
      id: 'schema-draft',
      size: 'lg',
      eyebrow: 'Schema change draft',
      title: existing ? `Draft a change to ${entry.name}.${existing.name}` : `Draft a new field on ${entry.name}`,
      description: 'A static dashboard cannot run ALTER TABLE. This builds the migration; you run it, then rebuild the map.',
      content: render(draft),
      footer: `<button type="button" class="btn btn-secondary" data-draft-copy><i class="fa-regular fa-copy" aria-hidden="true"></i>Copy SQL</button>
               <button type="button" class="btn btn-primary" data-draft-save><i class="fa-regular fa-bookmark" aria-hidden="true"></i>Keep draft</button>`
    });
    const readValues = () => ({
      table: entry.name,
      column: qs('[data-draft="column"]', modal.element)?.value.trim() || '<column>',
      type: qs('[data-draft="type"]', modal.element)?.value.trim() || 'text',
      default: qs('[data-draft="default"]', modal.element)?.value.trim() || '',
      doc: qs('[data-draft="doc"]', modal.element)?.value.trim() || '',
      notnull: qs('[data-draft="notnull"]', modal.element)?.value === '1'
    });
    const refresh = () => {
      const sql = qs('[data-draft-sql]', modal.element);
      if (sql) sql.textContent = draftSql(entry, readValues());
    };
    qsa('[data-draft]', modal.element).forEach((input) => input.addEventListener('input', refresh));
    qs('[data-draft-copy]', modal.element)?.addEventListener('click', () => {
      copyText(qs('[data-draft-sql]', modal.element).textContent);
      NC.components.toast('Migration SQL copied.', 'success');
    });
    qs('[data-draft-save]', modal.element)?.addEventListener('click', () => {
      const values = readValues();
      const all = drafts().filter((item) => !(item.table === values.table && item.column === values.column));
      all.push({ ...values, drafted_at: new Date().toISOString() });
      saveDrafts(all);
      NC.components.closeModal();
      NC.components.toast(`${values.table}.${values.column} kept in Drafts.`, 'success', { title: 'Draft saved' });
      if (state.tab === 'draft') renderDetail(entry);
    });
  }

  function draftsHtml(entry) {
    const all = drafts();
    const mine = all.filter((item) => item.table === entry.name);
    const elsewhere = all.filter((item) => item.table !== entry.name);
    const card = (item) => `
      <div class="schema-draft-card">
        <p class="schema-draft-name"><code>${escapeHTML(item.table)}.${escapeHTML(item.column)}</code> <span class="schema-type">${escapeHTML(item.type)}</span>${item.notnull ? ' <span class="schema-null is-required">required</span>' : ''}</p>
        ${item.doc ? `<p class="schema-doc">${escapeHTML(item.doc)}</p>` : ''}
        <pre class="schema-sql">${escapeHTML(draftSql(tableByName(item.table) || { name: item.table }, item))}</pre>
        <div class="schema-draft-actions">
          <button type="button" class="btn btn-ghost btn-sm" data-draft-copy-one="${escapeHTML(item.table)}.${escapeHTML(item.column)}"><i class="fa-regular fa-copy" aria-hidden="true"></i>Copy</button>
          <button type="button" class="btn btn-ghost btn-sm" data-draft-remove="${escapeHTML(item.table)}.${escapeHTML(item.column)}"><i class="fa-regular fa-trash" aria-hidden="true"></i>Remove</button>
        </div>
      </div>`;
    return `
      <div class="schema-draft-head">
        <div>
          <h3 class="section-mini-title"><i class="fa-duotone fa-solid fa-pen-ruler" aria-hidden="true"></i>Changes drafted for ${escapeHTML(entry.name)}</h3>
          <p class="schema-relation-hint">Stored in this browser only — they are a worklist for whoever runs migrations, not a record the database knows about.</p>
        </div>
        <button type="button" class="btn btn-primary btn-sm" data-schema-draft-new><i class="fa-regular fa-plus" aria-hidden="true"></i>Draft a new field</button>
      </div>
      ${mine.length ? mine.map(card).join('') : NC.components.emptyState({ icon: 'fa-pen-ruler', title: 'Nothing drafted here', description: 'Use Draft a new field, or the pencil on any row of the Fields tab.' })}
      ${elsewhere.length ? `<h3 class="section-mini-title">Drafted on other tables (${elsewhere.length})</h3>${elsewhere.map(card).join('')}` : ''}
      ${all.length ? `<button type="button" class="btn btn-secondary btn-sm" data-draft-export><i class="fa-regular fa-file-code" aria-hidden="true"></i>Copy every draft as one migration</button>` : ''}`;
  }

  // ------------------------------------------------------------------ render --
  function renderDetail(entry) {
    const host = qs('#schema-detail', state.root);
    if (!host || !entry) return;
    const map = catalog();
    const view = map.views.find((item) => item.name === state.table);
    host.innerHTML = `${detailHeader(entry)}
      <div class="schema-detail-body">
        ${state.tab === 'fields' ? fieldsHtml(entry)
          : state.tab === 'relations' ? relationsHtml(entry)
            : state.tab === 'access' ? accessHtml(entry)
              : state.tab === 'draft' ? draftsHtml(entry)
                : view ? `<p class="schema-doc">${escapeHTML(view.doc || '')}</p><pre class="schema-sql">${escapeHTML(view.sql || '')}</pre>`
                  : rowsControlsHtml(entry) + '<div data-schema-rows></div>'}
      </div>`;
    bindDetail(entry);
    if (state.tab === 'rows' && !view && !state.rows.length && !state.rowsLoading && !state.rowsError) loadRows(entry);
  }

  function render() {
    const container = state.container;
    const map = catalog();
    if (!container || !map) return;
    const entry = tableByName(state.table) || map.tables[0];
    state.table = entry?.name || null;
    container.innerHTML = `
      ${NC.components.pageHeader({
        eyebrow: 'Architecture',
        title: 'Database map',
        description: 'Every table the app and the dashboard use, field by field, with the policies that decide who may read or write each one. Live rows can be edited where the RLS allows it; schema changes are drafted as SQL, never run from a browser.',
        actions: `<span class="schema-legend">
            <span><i class="schema-dot is-ok"></i>matches the SQL</span>
            <span><i class="schema-dot is-drift"></i>fields differ</span>
            <span><i class="schema-dot is-gated"></i>needs another permission</span>
            <span><i class="schema-dot is-denied"></i>refused for this role</span>
            <span><i class="schema-dot is-missing"></i>not in the database</span>
          </span>`
      })}
      ${metricsHtml()}
      ${toolbarHtml()}
      <div class="schema-layout">
        <aside class="surface schema-index" aria-label="Tables">${indexHtml()}</aside>
        <section class="surface schema-detail" id="schema-detail">${entry ? '' : NC.components.skeleton(4, 3)}</section>
      </div>`;
    state.root = container;
    bindShell();
    if (entry) renderDetail(entry);
  }

  // ------------------------------------------------------------------ events --
  function bindShell() {
    const container = state.container;
    qs('[data-schema-search]', container)?.addEventListener('input', debounce((event) => {
      state.query = event.target.value;
      const active = qs('.schema-item.is-active');
      render();
      if (active) qs('.schema-item.is-active')?.focus?.();
    }, 220));
    qsa('[data-schema-domain]', container).forEach((button) => button.addEventListener('click', () => {
      state.domain = button.dataset.schemaDomain;
      render();
    }));
    qs('[data-schema-drift]', container)?.addEventListener('change', (event) => {
      state.onlyDrift = event.target.checked;
      render();
    });
    qs('[data-schema-probe]', container)?.addEventListener('click', () => probe());
    qs('[data-schema-export]', container)?.addEventListener('click', () => {
      const blob = new Blob([JSON.stringify({ map: catalog(), live: live.tables }, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'ningshingche-database-map.json';
      link.click();
      URL.revokeObjectURL(url);
    });
    qsa('[data-schema-table]', container).forEach((button) => button.addEventListener('click', () => selectTable(button.dataset.schemaTable)));
    qsa('[data-schema-view]', container).forEach((button) => button.addEventListener('click', () => selectTable(button.dataset.schemaView)));
  }

  function selectTable(name) {
    state.token += 1;      // an in-flight read for the old table must not paint over this one
    state.table = name;
    state.rows = [];
    state.rowsError = '';
    state.offset = 0;
    state.filter = { column: '', op: 'eq', value: '' };
    state.order = '';
    state.openRow = null;
    NC.utils.routeTo('schema', { table: name });
    render();
    if (window.CSS?.escape) qs(`[data-schema-table="${window.CSS.escape(name)}"]`)?.scrollIntoView?.({ block: 'nearest' });
  }

  function bindDetail(entry) {
    const container = state.container;
    qsa('[data-schema-tab]', container).forEach((button) => button.addEventListener('click', () => {
      state.token += 1;
      state.tab = button.dataset.schemaTab;
      renderDetail(entry);
    }));
    qsa('[data-schema-jump]', container).forEach((link) => link.addEventListener('click', (event) => {
      event.preventDefault();
      selectTable(link.dataset.schemaJump);
    }));
    qsa('[data-schema-focus]', container).forEach((button) => button.addEventListener('click', () => {
      state.filter = { column: button.dataset.schemaFocus, op: 'eq', value: '' };
      state.tab = 'rows';
      renderDetail(entry);
    }));
    qsa('[data-schema-note]', container).forEach((button) => button.addEventListener('click', () => openNoteModal(entry, button.dataset.schemaNote)));
    qsa('[data-schema-draft]', container).forEach((button) => button.addEventListener('click', () => openDraftModal(entry, button.dataset.schemaDraft)));
    qs('[data-schema-copy-table]', container)?.addEventListener('click', () => {
      copyText(JSON.stringify(entry, null, 2));
      NC.components.toast(`${entry.name} copied as JSON.`, 'success');
    });
    if (state.tab === 'rows') bindRows(entry);
    if (state.tab === 'draft') bindDrafts(entry);
  }

  function openNoteModal(entry, column) {
    const col = entry.columns.find((item) => item.name === column) || {};
    const key = `${entry.name}.${column}`;
    const modal = NC.components.openModal({
      id: 'schema-note',
      size: 'md',
      eyebrow: 'Editor note',
      title: `${entry.name}.${column}`,
      description: 'Kept in this browser so the map can carry the house rules the SQL does not state. Export them with the map before relying on them as documentation.',
      content: `<label class="field"><span class="field-label">Note for ${escapeHTML(column)}</span>
        <textarea class="form-textarea" rows="4" data-note-text>${escapeHTML(notes()[key] || '')}</textarea></label>
        ${col.doc ? `<p class="schema-doc"><strong>From the SQL:</strong> ${escapeHTML(col.doc)}</p>` : ''}`,
      footer: `<button type="button" class="btn btn-secondary" data-note-clear>Clear</button>
               <button type="button" class="btn btn-primary" data-note-save><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i>Save note</button>`
    });
    qs('[data-note-save]', modal.element)?.addEventListener('click', () => {
      saveNote(entry.name, column, qs('[data-note-text]', modal.element).value.trim());
      NC.components.closeModal();
      renderDetail(entry);
    });
    qs('[data-note-clear]', modal.element)?.addEventListener('click', () => {
      saveNote(entry.name, column, '');
      NC.components.closeModal();
      renderDetail(entry);
    });
  }

  function bindRows(entry) {
    const container = state.container;
    const host = qs('[data-schema-rows]', container);
    if (host) host.innerHTML = rowsHtml(entry);
    const rerenderRows = () => { if (host) host.innerHTML = rowsHtml(entry); bindRowEvents(entry, host); };
    const select = qs('[data-schema-filter-column]', container);
    select?.addEventListener('change', () => { state.filter.column = select.value; state.offset = 0; loadRows(entry); });
    qs('[data-schema-filter-op]', container)?.addEventListener('change', (event) => { state.filter.op = event.target.value; });
    qs('[data-schema-filter-value]', container)?.addEventListener('keydown', (event) => {
      if (event.key === 'Enter') { state.filter.value = event.target.value; state.offset = 0; loadRows(entry); }
    });
    qs('[data-schema-order]', container)?.addEventListener('change', (event) => { state.order = event.target.value; state.offset = 0; loadRows(entry); });
    qs('[data-schema-all-columns]', container)?.addEventListener('change', (event) => { state.showAllColumns = event.target.checked; rerenderRows(); });
    qs('[data-schema-new]', container)?.addEventListener('click', () => openInsert(entry));
    qs('[data-schema-prev]', container)?.addEventListener('click', () => { state.offset = Math.max(0, state.offset - state.limit); loadRows(entry); });
    qs('[data-schema-next]', container)?.addEventListener('click', () => { state.offset += state.limit; loadRows(entry); });
    bindRowEvents(entry, host);
  }

  function bindRowEvents(entry, host) {
    if (!host) return;
    qsa('[data-schema-open]', host).forEach((button) => button.addEventListener('click', () => {
      state.openRow = state.openRow === button.dataset.schemaOpen ? null : button.dataset.schemaOpen;
      host.innerHTML = rowsHtml(entry);
      bindRowEvents(entry, host);
    }));
    qsa('[data-schema-copy-row]', host).forEach((button) => button.addEventListener('click', () => {
      const row = state.rows.find((item) => rowKey(entry, item) === button.closest('[data-schema-editor]').dataset.schemaEditor);
      copyText(JSON.stringify(row, null, 2));
      NC.components.toast('Row copied as JSON.', 'success');
    }));
    qsa('[data-schema-editor]', host).forEach((form) => {
      const row = state.rows.find((item) => rowKey(entry, item) === form.dataset.schemaEditor);
      form.addEventListener('submit', (event) => { event.preventDefault(); saveRow(entry, row, form); });
      form.querySelector('[data-schema-soft-delete]')?.addEventListener('click', async () => {
        const style = entry.delete_style;
        const body = style.kind === 'timestamp' ? { [style.column]: new Date().toISOString() } : { [style.column]: hiddenValue(entry) };
        try {
          await patchColumn(entry, row, body);
          NC.components.toast(`${entry.name}: ${Object.keys(body)[0]} = ${Object.values(body)[0]}.`, 'success');
          loadRows(entry);
        } catch (error) {
          NC.components.toast(NC.api.userMessage(error), 'error', { title: 'The database refused' });
        }
      });
      form.querySelector('[data-schema-restore]')?.addEventListener('click', async () => {
        const style = entry.delete_style;
        const body = style.kind === 'timestamp' ? { [style.column]: null } : { [style.column]: visibleValue(entry) };
        try {
          await patchColumn(entry, row, body);
          NC.components.toast(`${entry.name}: ${Object.keys(body)[0]} = ${body[style.column] === null ? 'null' : body[style.column]}.`, 'success');
          loadRows(entry);
        } catch (error) {
          NC.components.toast(NC.api.userMessage(error), 'error', { title: 'The database refused' });
        }
      });
      form.querySelector('[data-schema-delete]')?.addEventListener('click', async () => {
        const ok = await NC.components.confirm({
          title: `Delete this ${entry.name} row?`,
          details: entry.soft_delete ? `The table has a ${entry.soft_delete} column: hiding the row is usually what the app expects. Delete only if the row must disappear.` : 'This table has no soft-delete column, so the row is removed for good.',
          confirmLabel: 'Delete row'
        });
        if (!ok) return;
        const params = new URLSearchParams({ [entry.primary_key]: `eq.${row[entry.primary_key]}` });
        try {
          await NC.api.request(`${NC_CONFIG.supabase.url}${NC_CONFIG.supabase.restPath}/${entry.name}?${params}`, { method: 'DELETE' });
          NC.components.toast('Row deleted.', 'success');
          loadRows(entry);
        } catch (error) {
          NC.components.toast(NC.api.userMessage(error), 'error', { title: 'Delete refused' });
        }
      });
    });
  }

  function openInsert(entry) {
    const cols = entry.columns.filter((col) => !col.generated && col.name !== entry.primary_key);
    const modal = NC.components.openModal({
      id: 'schema-insert',
      size: 'lg',
      eyebrow: 'New row',
      title: `Insert into ${entry.name}`,
      description: 'Defaults come from the tracked SQL. Anything you leave blank is sent as null unless the column is required.',
      content: `<div class="form-grid-2">${cols.map((col) => {
        const type = inputTypeFor(col);
        return `<label class="field"><span class="field-label">${escapeHTML(col.name)} <code class="schema-type">${escapeHTML(col.type)}</code></span>
          ${type === 'boolean'
            ? `<select class="form-select" data-new="${escapeHTML(col.name)}"><option value="">null</option><option value="true">true</option><option value="false">false</option></select>`
            : type === 'longtext' || type === 'json' || type === 'array'
              ? `<textarea class="form-textarea" rows="3" data-new="${escapeHTML(col.name)}" placeholder="${escapeHTML(col.default || '')}"></textarea>`
              : `<input class="form-input" data-new="${escapeHTML(col.name)}" placeholder="${escapeHTML(col.default || '')}">`}
          <span class="field-hint">${col.notnull ? 'required · ' : ''}${escapeHTML(col.doc || '')}</span></label>`;
      }).join('')}</div>`,
      footer: '<button type="button" class="btn btn-secondary" data-modal-close>Cancel</button><button type="button" class="btn btn-primary" data-new-save>Insert row</button>'
    });
    qs('[data-new-save]', modal.element)?.addEventListener('click', async () => {
      const payload = {};
      qsa('[data-new]', modal.element).forEach((input) => {
        const col = entry.columns.find((item) => item.name === input.dataset.new);
        if (input.value === '') { if (col?.notnull) payload[col.name] = col.default || (inputTypeFor(col) === 'boolean' ? false : ''); return; }
        if (inputTypeFor(col) === 'boolean') payload[col.name] = input.value === 'true';
        else if (inputTypeFor(col) === 'array') payload[col.name] = input.value.split(',').map((item) => item.trim()).filter(Boolean);
        else if (inputTypeFor(col) === 'json') {
          try { payload[col.name] = JSON.parse(input.value); } catch { NC.components.toast(`${col.name} is not valid JSON.`, 'error'); throw new Error('bad json'); }
        } else payload[col.name] = input.value;
      });
      try {
        await NC.api.insert(entry.name, payload);
        NC.components.closeModal();
        NC.components.toast(`Row added to ${entry.name}.`, 'success');
        loadRows(entry);
      } catch (error) {
        NC.components.toast(NC.api.userMessage(error), 'error', { title: 'Insert refused' });
      }
    });
  }

  function bindDrafts(entry) {
    const container = state.container;
    qs('[data-schema-draft-new]', container)?.addEventListener('click', () => openDraftModal(entry, ''));
    qsa('[data-draft-copy-one]', container).forEach((button) => button.addEventListener('click', () => {
      const [table, column] = button.dataset.draftCopyOne.split('.');
      const item = drafts().find((draft) => draft.table === table && draft.column === column);
      copyText(draftSql(tableByName(table) || { name: table }, item));
      NC.components.toast('Draft SQL copied.', 'success');
    }));
    qsa('[data-draft-remove]', container).forEach((button) => button.addEventListener('click', () => {
      const [table, column] = button.dataset.draftRemove.split('.');
      saveDrafts(drafts().filter((draft) => !(draft.table === table && draft.column === column)));
      renderDetail(entry);
    }));
    qs('[data-draft-export]', container)?.addEventListener('click', () => {
      const sql = drafts().map((item) => draftSql(tableByName(item.table) || { name: item.table }, item)).join('\n\n');
      copyText(sql);
      NC.components.toast(`${drafts().length} drafts copied as one migration.`, 'success');
    });
  }

  NC.views.schema = {
    async render(container, context = {}) {
      state.container = container;
      if (!catalog()) {
        container.innerHTML = `${NC.components.pageHeader({ eyebrow: 'Architecture', title: 'Database map' })}${NC.components.errorState(null, { title: 'The map is not here', message: 'assets/js/schema-catalog.js is missing. Build it with python3 schema/build_database_map.py and load it before app.js.', retry: false })}`;
        return;
      }
      const wanted = context.params?.get?.('table') || state.table;
      if (wanted && tableByName(wanted)) state.table = wanted;
      if (!state.table) state.table = catalog().tables[0].name;
      render();
    }
  };
})(window.NC);
