(function (NC) {
  'use strict';

  const { escapeHTML, formData, validateFields, debounce } = NC.utils;

  // App announcements (migrations 055 + 076): the startup modal the app
  // shows on launch, and the Android notification sent when one goes
  // live. The app reads only published rows inside their window;
  // auto_popup decides whether it also pops up on start (once a day),
  // push_on_publish whether publishing sends the notification to
  // signed-in installs. Push delivery needs the Firebase secrets on the
  // Supabase side; until then the modal still works on its own.
  const KIND_LABELS = { festival: 'Festival', greeting: 'Greeting', notice: 'Notice', custom: 'Custom' };
  const state = new NC.crud.ListState('announcements', { searchFields: ['title', 'body', 'kind'], sortKey: 'priority', sortDirection: 'desc' });
  let root;

  function kindLabel(record) {
    return KIND_LABELS[record.kind] || record.kind || '—';
  }

  function windowText(record) {
    const start = record.starts_at ? String(record.starts_at).slice(0, 16).replace('T', ' ') : '';
    const end = record.ends_at ? String(record.ends_at).slice(0, 16).replace('T', ' ') : '';
    if (start && end) return `${start} → ${end}`;
    if (start) return `from ${start}`;
    if (end) return `until ${end}`;
    return 'Always';
  }

  function chip(on, onText, offText) {
    return on
      ? `<span class="status-badge status-success">${escapeHTML(onText)}</span>`
      : `<span class="status-badge status-neutral">${escapeHTML(offText)}</span>`;
  }

  function renderList() {
    const content = root.querySelector('[data-announcements-content]');
    const { rows, total } = state.paged();
    if (!total) {
      content.innerHTML = NC.components.emptyState({
        icon: 'fa-bullhorn',
        title: state.query ? 'No announcements match your search' : 'No announcements yet',
        description: state.query ? 'Try a different title or message.' : 'Add the first announcement — it pops up in the app on start and can push a notification when published.',
        action: state.query ? '' : `<button type="button" class="btn btn-primary" data-add-announcement><i class="fa-regular fa-plus" aria-hidden="true"></i>Add announcement</button>`
      });
      bindListEvents(content);
      return;
    }
    const body = rows.map((record) => `<tr>
      <td data-label="Title"><strong>${escapeHTML(record.title || '')}</strong><small>${escapeHTML((record.body || '').slice(0, 90))}</small></td>
      <td data-label="Kind">${escapeHTML(kindLabel(record))}</td>
      <td data-label="Window">${escapeHTML(windowText(record))}</td>
      <td data-label="Priority">${escapeHTML(record.priority ?? 0)}</td>
      <td data-label="Auto pop-up">${chip(record.auto_popup !== false, 'On', 'Off')}</td>
      <td data-label="Push">${chip(record.push_on_publish !== false, 'On publish', 'Silent')}</td>
      <td data-label="Live">${record.is_active ? '<span class="status-badge status-success">Live</span>' : '<span class="status-badge status-neutral">Draft</span>'}</td>
      <td data-label="Actions" class="text-right">${NC.components.rowActions([
        { action: 'toggle', id: record.id, label: record.is_active ? 'Unpublish' : 'Publish now', icon: record.is_active ? 'fa-toggle-off' : 'fa-toggle-on' },
        { action: 'edit', id: record.id, label: 'Edit announcement', icon: 'fa-pen' },
        { action: 'delete', id: record.id, label: 'Delete announcement', icon: 'fa-trash', danger: true }
      ])}</td>
    </tr>`).join('');
    const head = `<tr><th><button type="button" data-sort="title">Announcement ${NC.crud.sortIcon(state, 'title')}</button></th><th>Kind</th><th>Window</th><th><button type="button" data-sort="priority">Priority ${NC.crud.sortIcon(state, 'priority')}</button></th><th>Auto pop-up</th><th>Push</th><th>Live</th><th class="text-right">Actions</th></tr>`;
    content.innerHTML = `${NC.components.tableShell({ caption: 'App announcements', minWidth: '950px', head, body })}${NC.components.pagination({ page: state.page, pageSize: state.pageSize, total })}`;
    bindListEvents(content);
  }

  function bindListEvents(scope = root) {
    scope.querySelectorAll('[data-add-announcement]').forEach((button) => button.addEventListener('click', () => openForm()));
    scope.querySelectorAll('[data-action]').forEach((button) => button.addEventListener('click', async () => {
      const record = state.records.find((item) => String(item.id) === button.dataset.id);
      if (!record) return;
      if (button.dataset.action === 'edit') openForm(record);
      if (button.dataset.action === 'toggle') toggleActive(record);
      if (button.dataset.action === 'delete') remove(record);
    }));
    NC.crud.bindPagination(root, state, renderList);
    NC.crud.bindSort(root, state, renderList);
  }

  async function toggleActive(record) {
    try {
      await NC.api.update('announcements', record.id, { is_active: !record.is_active });
      NC.components.toast(record.is_active
        ? 'Announcement unpublished.'
        : 'Announcement published.' + (record.push_on_publish === false ? '' : ' Push notification sent to installed apps.'), 'success');
      await load();
    } catch (error) {
      console.error(error);
      NC.components.toast(NC.api.userMessage(error, 'Unable to change this announcement.'), 'error');
    }
  }

  function field(label, name, value, extra = '') {
    return `<div class="field"><label class="field-label" for="ann-${name}">${label}</label><input class="form-input" id="ann-${name}" name="${name}" value="${escapeHTML(value ?? '')}" ${extra}><p class="field-error hidden" data-field-error="${name}"></p></div>`;
  }

  function toIso(localValue) {
    if (!localValue) return null;
    const date = new Date(localValue);
    return Number.isNaN(date.getTime()) ? null : date.toISOString();
  }

  function openForm(record = null) {
    const kindOptions = Object.entries(KIND_LABELS)
      .map(([value, text]) => `<option value="${escapeHTML(value)}"${record?.kind === value ? ' selected' : ''}>${escapeHTML(text)}</option>`)
      .join('');
    const content = `<form id="announcement-form" class="form-stack" novalidate>
      <div class="field"><label class="field-label" for="ann-kind">Kind</label><select class="form-input" id="ann-kind" name="kind">${kindOptions}</select><p class="field-error hidden" data-field-error="kind"></p></div>
      ${field('Title <span aria-hidden="true">*</span>', 'title', record?.title, 'required')}
      <div class="field"><label class="field-label" for="ann-body">Message</label><textarea class="form-textarea min-h-24" id="ann-body" name="body" placeholder="Plain message shown under the title. Leave empty when using HTML below.">${escapeHTML(record?.body || '')}</textarea><p class="field-error hidden" data-field-error="body"></p></div>
      ${NC.media.imageUploaderHTML({ id: 'announcement-image', label: 'Image', hint: 'Shown at the top of the popup. Uploaded to ImgBB.' })}
      ${field('Video URL (YouTube / Vimeo)', 'video_url', record?.video_url, 'placeholder="https://www.youtube.com/watch?v=…"')}
      <div class="field"><label class="field-label" for="ann-html">Custom HTML (advanced)</label><textarea class="form-textarea" id="ann-html" name="html" rows="6" placeholder="When set, the app renders this exactly as written instead of the title/message/image above.">${escapeHTML(record?.html || '')}</textarea><p class="field-error hidden" data-field-error="html"></p></div>
      <div class="form-grid-2">
        ${field('Button label', 'action_label', record?.action_label, 'placeholder="Read more"')}
        ${field('Button link', 'action_url', record?.action_url, 'placeholder="https://ningshingche.com/…"')}
      </div>
      <div class="form-grid-2">
        ${field('Priority', 'priority', record?.priority ?? 0, 'type="number" step="1"')}
        ${field('Starts at', 'starts_at', (record?.starts_at || '').slice(0, 16), 'type="datetime-local"')}
      </div>
      <div class="form-grid-2">
        ${field('Ends at', 'ends_at', (record?.ends_at || '').slice(0, 16), 'type="datetime-local"')}
        <div class="field"><span class="field-label">Options</span>
          <label class="field-label"><input type="checkbox" name="is_active" ${record?.is_active === false ? '' : 'checked'}> Published (live in the app)</label>
          <label class="field-label"><input type="checkbox" name="auto_popup" ${record?.auto_popup === false ? '' : 'checked'}> Auto-show popup on app start</label>
          <label class="field-label"><input type="checkbox" name="push_on_publish" ${record?.push_on_publish === false ? '' : 'checked'}> Send Android notification when published</label>
        </div>
      </div>
      <p class="toolbar-note"><i class="fa-regular fa-circle-info" aria-hidden="true"></i>Publishing sends the notification to signed-in installs when Push is on. The popup shows once a day per reader while the window is open; higher priority wins when several are live.</p>
    </form>`;
    NC.components.openModal({
      title: record ? 'Edit announcement' : 'Add announcement',
      eyebrow: 'App announcements',
      size: 'md',
      description: 'What readers see on app start — and, when published, in their notification shade.',
      content,
      footer: `<button type="button" class="btn btn-secondary" data-modal-close>Cancel</button><button type="submit" form="announcement-form" class="btn btn-primary" data-save-announcement><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i>${record ? 'Save changes' : 'Add announcement'}</button>`,
      onOpen: (modalRoot) => {
        const form = modalRoot.querySelector('#announcement-form');
        const imageUploader = NC.media.mountImageUploader(modalRoot.querySelector('#announcement-image'), { initial: record?.image_url || '' });
        form.addEventListener('submit', async (event) => {
          event.preventDefault();
          const data = formData(form);
          const button = modalRoot.querySelector('[data-save-announcement]');
          const startsIso = toIso(data.starts_at);
          const endsIso = toIso(data.ends_at);
          const windowOk = !startsIso || !endsIso || endsIso >= startsIso;
          const errors = {
            title: data.title ? '' : 'A title is required.',
            ends_at: windowOk ? '' : 'The end must be after the start.'
          };
          if (!validateFields(form, errors)) return;
          if (imageUploader.isUploading()) {
            NC.components.toast('Wait for the image upload to finish.', 'warning');
            return;
          }
          if (!imageUploader.validate()) return;
          NC.utils.setButtonLoading(button, true, 'Saving…');
          try {
            const payload = {
              kind: data.kind || 'custom',
              title: data.title,
              body: data.body || '',
              html: data.html || '',
              image_url: imageUploader.getValue().url || '',
              video_url: data.video_url || '',
              action_label: data.action_label || '',
              action_url: data.action_url || '',
              priority: Number(data.priority || 0),
              starts_at: startsIso,
              ends_at: endsIso,
              is_active: data.is_active !== false,
              auto_popup: data.auto_popup !== false,
              push_on_publish: data.push_on_publish !== false
            };
            const uid = NC.state.session?.user?.id;
            if (!record && uid) payload.created_by = uid;
            await NC.crud.save('announcements', record?.id, payload);
            NC.components.toast(`Announcement ${record ? 'updated' : 'added'} successfully.`, 'success');
            NC.components.closeModal();
            await load();
          } catch (error) {
            console.error(error);
            NC.components.toast(NC.api.userMessage(error, 'Unable to save this announcement.'), 'error');
          } finally {
            NC.utils.setButtonLoading(button, false);
          }
        });
      }
    });
  }

  async function remove(record) {
    const accepted = await NC.components.confirm({
      title: 'Delete announcement?',
      description: `“${record.title || ''}” will be permanently removed. Readers will no longer see it.`,
      confirmLabel: 'Delete announcement'
    });
    if (!accepted) return;
    try {
      await NC.api.remove('announcements', record.id);
      NC.components.toast('Announcement deleted.', 'success');
      await load();
    } catch (error) {
      console.error(error);
      NC.components.toast(NC.api.userMessage(error, 'Unable to delete this announcement.'), 'error');
    }
  }

  async function load(context = {}) {
    const content = root.querySelector('[data-announcements-content]');
    content.innerHTML = NC.components.skeleton(6, 5);
    try {
      const result = await NC.api.list('announcements', { select: '*', order: 'priority.desc,created_at.desc', limit: 500 });
      if (NC.crud.isStaleNavigation(context)) return;
      state.setRecords(result.data);
      renderList();
      if (context.params?.get('action') === 'new') openForm();
    } catch (error) {
      NC.crud.handleLoadError(content, error, () => load(context), context);
    }
  }

  function render(container, context = {}) {
    root = container;
    root.innerHTML = `
      ${NC.components.pageHeader({ eyebrow: 'Content', title: 'Announcements', description: 'Startup popups in the app, with an Android notification when one is published.', breadcrumb: [{ label: 'Announcements' }], actions: `<button type="button" class="btn btn-primary" data-add-announcement><i class="fa-regular fa-plus" aria-hidden="true"></i>Add announcement</button>` })}
      <section class="surface">
        <div class="list-toolbar">
          <label class="search-field"><i class="fa-regular fa-magnifying-glass" aria-hidden="true"></i><span class="sr-only">Search announcements</span><input type="search" placeholder="Search title or message…" data-announcement-search></label>
          <span class="toolbar-note"><i class="fa-regular fa-circle-info" aria-hidden="true"></i>Drafts stay invisible; publishing can send the push.</span>
        </div>
        <div data-announcements-content>${NC.components.skeleton(6, 5)}</div>
      </section>`;
    root.querySelector('[data-add-announcement]').addEventListener('click', () => openForm());
    root.querySelector('[data-announcement-search]').addEventListener('input', debounce((event) => { state.setQuery(event.target.value); renderList(); }, 220));
    return load(context);
  }

  NC.views.announcements = { render };
})(window.NC);
