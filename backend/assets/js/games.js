(function (NC) {
  'use strict';

  const { escapeHTML, formData, validateFields, debounce } = NC.utils;

  // The two game datasets the app reads live (migration 075): Word
  // Tangle (শব্দজট) words and the Manipuri Quiz question bank. Edits
  // here are what the next game open deals — the app caches the last
  // good copy and falls back to the shipped CSVs offline, so retiring
  // a row (is_active) is the safe way to pull a bad entry.
  const DATASETS = {
    words: {
      table: 'gameWords',
      singular: 'word',
      searchFields: ['word', 'hint', 'category'],
      emptyTitle: 'No words yet',
      emptyDescription: 'Add the first Word Tangle word.'
    },
    quiz: {
      table: 'gameQuiz',
      singular: 'question',
      searchFields: ['category', 'question', 'source', 'options'],
      emptyTitle: 'No questions yet',
      emptyDescription: 'Add the first Manipuri Quiz question.'
    }
  };

  const wordState = new NC.crud.ListState('gameWords', { searchFields: DATASETS.words.searchFields, sortKey: 'id', sortDirection: 'asc' });
  const quizState = new NC.crud.ListState('gameQuiz', { searchFields: DATASETS.quiz.searchFields, sortKey: 'id', sortDirection: 'asc' });
  let dataset = 'words';
  let root;

  const activeState = () => (dataset === 'words' ? wordState : quizState);
  const config = () => DATASETS[dataset];
  const levelName = (value) => ({ 1: 'Easy', 2: 'Medium', 3: 'Hard' })[Number(value)] || '—';

  function recordLabel(record) {
    return dataset === 'words' ? record.word : record.question;
  }

  function renderList() {
    const content = root.querySelector('[data-games-content]');
    const { rows, total } = activeState().paged();
    if (!total) {
      content.innerHTML = NC.components.emptyState({
        icon: 'fa-gamepad',
        title: activeState().query ? 'No entries match your search' : config().emptyTitle,
        description: activeState().query ? 'Try a different word, hint, category, or question.' : config().emptyDescription,
        action: activeState().query ? '' : `<button type="button" class="btn btn-primary" data-add-game><i class="fa-regular fa-plus" aria-hidden="true"></i>Add ${config().singular}</button>`
      });
      bindListEvents(content);
      return;
    }
    const body = rows.map((record) => {
      const own = dataset === 'words'
        ? `<td data-label="Word"><strong>${escapeHTML(record.word)}</strong><small>${escapeHTML(record.hint || '')}</small></td>
           <td data-label="Category">${escapeHTML(record.category || '—')}</td>
           <td data-label="Level">${levelName(record.level)}</td>`
        : `<td data-label="Question"><strong>${escapeHTML(record.question || '')}</strong><small>${escapeHTML((record.options || []).join(' · '))}</small></td>
           <td data-label="Category">${escapeHTML(record.category || '—')}</td>
           <td data-label="Difficulty">${levelName(record.difficulty)} · answer ${escapeHTML(String(Number(record.answer_index) + 1) || '—')}</td>`;
      return `<tr>
        <td data-label="ID">${escapeHTML(record.id)}</td>
        ${own}
        <td data-label="Live">${record.is_active === false
          ? '<span class="status-badge status-neutral">Off</span>'
          : '<span class="status-badge status-success">Live</span>'}</td>
        <td data-label="Actions" class="text-right">${NC.components.rowActions([
          { action: 'toggle', id: record.id, label: record.is_active === false ? 'Make live' : 'Take offline', icon: record.is_active === false ? 'fa-toggle-off' : 'fa-toggle-on' },
          { action: 'edit', id: record.id, label: `Edit ${config().singular}`, icon: 'fa-pen' },
          { action: 'delete', id: record.id, label: `Delete ${config().singular}`, icon: 'fa-trash', danger: true }
        ])}</td>
      </tr>`;
    }).join('');
    const head = dataset === 'words'
      ? `<tr><th><button type="button" data-sort="id">ID ${NC.crud.sortIcon(activeState(), 'id')}</button></th><th><button type="button" data-sort="word">Word ${NC.crud.sortIcon(activeState(), 'word')}</button></th><th>Category</th><th>Level</th><th>Live</th><th class="text-right">Actions</th></tr>`
      : `<tr><th><button type="button" data-sort="id">ID ${NC.crud.sortIcon(activeState(), 'id')}</button></th><th><button type="button" data-sort="question">Question ${NC.crud.sortIcon(activeState(), 'question')}</button></th><th>Category</th><th>Difficulty</th><th>Live</th><th class="text-right">Actions</th></tr>`;
    content.innerHTML = `${NC.components.tableShell({ caption: dataset === 'words' ? 'Word Tangle words' : 'Manipuri Quiz questions', minWidth: '850px', head, body })}${NC.components.pagination({ page: activeState().page, pageSize: activeState().pageSize, total })}`;
    bindListEvents(content);
  }

  function bindListEvents(scope = root) {
    scope.querySelectorAll('[data-add-game]').forEach((button) => button.addEventListener('click', () => openForm()));
    scope.querySelectorAll('[data-action]').forEach((button) => button.addEventListener('click', async () => {
      const record = activeState().records.find((item) => String(item.id) === button.dataset.id);
      if (!record) return;
      if (button.dataset.action === 'edit') openForm(record);
      if (button.dataset.action === 'toggle') toggleActive(record);
      if (button.dataset.action === 'delete') remove(record);
    }));
    NC.crud.bindPagination(root, activeState(), renderList);
    NC.crud.bindSort(root, activeState(), renderList);
  }

  async function toggleActive(record) {
    try {
      await NC.api.update(config().table, record.id, { is_active: record.is_active === false });
      NC.components.toast(`${config().singular} ${record.is_active === false ? 'is live again' : 'taken offline'}. The app picks it up at the next game open.`, 'success');
      await load();
    } catch (error) {
      console.error(error);
      NC.components.toast(NC.api.userMessage(error, 'Unable to change this entry.'), 'error');
    }
  }

  function field(label, name, value, extra = '') {
    return `<div class="field"><label class="field-label" for="game-${name}">${label}</label><input class="form-input" id="game-${name}" name="${name}" value="${escapeHTML(value ?? '')}" ${extra}><p class="field-error hidden" data-field-error="${name}"></p></div>`;
  }

  function selectField(label, name, value, options) {
    const rendered = options.map(([v, text]) => `<option value="${escapeHTML(v)}"${String(v) === String(value) ? ' selected' : ''}>${escapeHTML(text)}</option>`).join('');
    return `<div class="field"><label class="field-label" for="game-${name}">${label}</label><select class="form-input" id="game-${name}" name="${name}">${rendered}</select><p class="field-error hidden" data-field-error="${name}"></p></div>`;
  }

  function openForm(record = null) {
    const isWords = dataset === 'words';
    const tier = (name, current) => selectField(name === 'level' ? 'Level' : 'Difficulty', name, current ?? 2, [['1', 'Easy'], ['2', 'Medium'], ['3', 'Hard']]);
    const content = isWords
      ? `<form id="game-form" class="form-stack" novalidate>
          ${record ? '' : field('ID <span aria-hidden="true">*</span>', 'id', '', 'type="number" min="1" step="1" required autofocus')}
          ${field('Word <span aria-hidden="true">*</span>', 'word', record?.word, 'required')}
          ${field('Hint <span aria-hidden="true">*</span>', 'hint', record?.hint, 'required')}
          ${field('Category <span aria-hidden="true">*</span>', 'category', record?.category, 'required')}
          ${tier('level', record?.level)}
          <div class="field"><label class="field-label"><input type="checkbox" name="is_active" ${record?.is_active === false ? '' : 'checked'}> Live in the app</label></div>
        </form>`
      : `<form id="game-form" class="form-stack" novalidate>
          ${record ? '' : field('ID <span aria-hidden="true">*</span>', 'id', '', 'type="number" min="1" step="1" required autofocus')}
          ${field('Category <span aria-hidden="true">*</span>', 'category', record?.category, 'required')}
          <div class="field"><label class="field-label" for="game-question">Question <span aria-hidden="true">*</span></label><textarea class="form-input" id="game-question" name="question" rows="3" required>${escapeHTML(record?.question || '')}</textarea><p class="field-error hidden" data-field-error="question"></p></div>
          ${field('Option 1 <span aria-hidden="true">*</span>', 'option1', record?.options?.[0], 'required')}
          ${field('Option 2 <span aria-hidden="true">*</span>', 'option2', record?.options?.[1], 'required')}
          ${field('Option 3 <span aria-hidden="true">*</span>', 'option3', record?.options?.[2], 'required')}
          ${field('Option 4 <span aria-hidden="true">*</span>', 'option4', record?.options?.[3], 'required')}
          ${selectField('Correct option', 'answer_index', record?.answer_index ?? 0, [['0', 'Option 1'], ['1', 'Option 2'], ['2', 'Option 3'], ['3', 'Option 4']])}
          ${field('Source', 'source', record?.source)}
          ${tier('difficulty', record?.difficulty)}
          <div class="field"><label class="field-label"><input type="checkbox" name="is_active" ${record?.is_active === false ? '' : 'checked'}> Live in the app</label></div>
        </form>`;
    NC.components.openModal({
      title: record ? `Edit ${config().singular}` : `Add ${config().singular}`,
      eyebrow: isWords ? 'Word Tangle (শব্দজট)' : 'Manipuri Quiz',
      size: 'md',
      description: 'Saved rows go live in the app at the next game open; take a row offline instead of deleting it when in doubt.',
      content,
      footer: `<button type="button" class="btn btn-secondary" data-modal-close>Cancel</button><button type="submit" form="game-form" class="btn btn-primary" data-save-game><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i>${record ? 'Save changes' : `Add ${config().singular}`}</button>`,
      onOpen: (modalRoot) => {
        const form = modalRoot.querySelector('#game-form');
        form.addEventListener('submit', async (event) => {
          event.preventDefault();
          const data = formData(form);
          const button = modalRoot.querySelector('[data-save-game]');
          let payload;
          let errors;
          if (isWords) {
            errors = {
              word: data.word && !/\s/.test(data.word) ? '' : 'One word, no spaces.',
              hint: data.hint ? '' : 'A hint is required.',
              category: data.category ? '' : 'A category is required.',
              id: record || (Number(data.id) > 0 ? '' : 'Give the word a numeric ID.')
            };
            payload = {
              word: data.word, hint: data.hint, category: data.category,
              level: Number(data.level), is_active: data.is_active !== false
            };
          } else {
            const options = [data.option1, data.option2, data.option3, data.option4];
            const optionsOk = options.every((option) => option) && new Set(options).size === 4;
            errors = {
              category: data.category ? '' : 'A category is required.',
              question: data.question ? '' : 'The question is required.',
              option1: optionsOk ? '' : 'Four different options are required.',
              id: record || (Number(data.id) > 0 ? '' : 'Give the question a numeric ID.')
            };
            payload = {
              category: data.category, question: data.question, options,
              answer_index: Number(data.answer_index), source: data.source || '',
              difficulty: Number(data.difficulty), is_active: data.is_active !== false
            };
          }
          if (!record) payload.id = Number(data.id);
          if (!validateFields(form, errors)) return;
          NC.utils.setButtonLoading(button, true, 'Saving…');
          try {
            await NC.crud.save(config().table, record?.id, payload);
            NC.components.toast(`${config().singular} ${record ? 'updated' : 'added'} successfully.`, 'success');
            NC.components.closeModal();
            await load();
          } catch (error) {
            console.error(error);
            NC.components.toast(NC.api.userMessage(error, 'Unable to save this entry.'), 'error');
          } finally {
            NC.utils.setButtonLoading(button, false);
          }
        });
      }
    });
  }

  async function remove(record) {
    const accepted = await NC.components.confirm({
      title: `Delete ${config().singular}?`,
      description: `“${recordLabel(record)}” will be permanently removed from the app dataset. Taking it offline keeps the row instead.`,
      confirmLabel: `Delete ${config().singular}`
    });
    if (!accepted) return;
    try {
      await NC.api.remove(config().table, record.id);
      NC.components.toast(`${config().singular} deleted.`, 'success');
      await load();
    } catch (error) {
      console.error(error);
      NC.components.toast(NC.api.userMessage(error, 'Unable to delete this entry.'), 'error');
    }
  }

  async function load(context = {}) {
    const content = root.querySelector('[data-games-content]');
    content.innerHTML = NC.components.skeleton(6, 5);
    try {
      const [wordsResult, quizResult] = await Promise.all([
        NC.api.list('gameWords', { select: '*', order: 'id.asc', limit: 2000 }),
        NC.api.list('gameQuiz', { select: '*', order: 'id.asc', limit: 2000 })
      ]);
      if (NC.crud.isStaleNavigation(context)) return;
      wordState.setRecords(wordsResult.data);
      quizState.setRecords(quizResult.data);
      const wanted = context.params?.get('dataset');
      if (wanted === 'quiz' || wanted === 'words') dataset = wanted;
      syncDatasetButtons();
      renderList();
      const action = context.params?.get('action');
      if (action === 'new') openForm();
    } catch (error) {
      NC.crud.handleLoadError(content, error, () => load(context), context);
    }
  }

  function syncDatasetButtons() {
    root.querySelectorAll('[data-dataset]').forEach((button) => {
      const active = button.dataset.dataset === dataset;
      button.classList.toggle('btn-primary', active);
      button.classList.toggle('btn-secondary', !active);
      button.setAttribute('aria-pressed', String(active));
    });
    const tierLabel = root.querySelector('[data-tier-label]');
    if (tierLabel) tierLabel.textContent = dataset === 'words' ? 'Level' : 'Difficulty';
  }

  function render(container, context = {}) {
    root = container;
    root.innerHTML = `
      ${NC.components.pageHeader({ eyebrow: 'Games', title: 'Game Datasets', description: 'Word Tangle words and Manipuri Quiz questions the app deals from. Edits go live at the next game open.', breadcrumb: [{ label: 'Game Datasets' }], actions: `<button type="button" class="btn btn-primary" data-add-game><i class="fa-regular fa-plus" aria-hidden="true"></i>Add entry</button>` })}
      <section class="surface">
        <div class="list-toolbar">
          <label class="search-field"><i class="fa-regular fa-magnifying-glass" aria-hidden="true"></i><span class="sr-only">Search dataset</span><input type="search" placeholder="Search words, hints, categories, questions…" data-game-search></label>
          <label class="field"><span data-tier-label>Level</span>
            <select class="form-input toolbar-select" data-tier-filter aria-label="Filter by level or difficulty">
              <option value="all">All</option><option value="1">Easy</option><option value="2">Medium</option><option value="3">Hard</option>
            </select>
          </label>
          <span class="toolbar-note"><i class="fa-regular fa-circle-info" aria-hidden="true"></i>Offline rows stay in the table but never reach the app.</span>
        </div>
        <div class="list-toolbar" role="group" aria-label="Dataset">
          <button type="button" class="btn btn-primary" data-dataset="words" aria-pressed="true">Word Tangle</button>
          <button type="button" class="btn btn-secondary" data-dataset="quiz" aria-pressed="false">Manipuri Quiz</button>
        </div>
        <div data-games-content>${NC.components.skeleton(6, 5)}</div>
      </section>`;
    root.querySelector('[data-add-game]').addEventListener('click', () => openForm());
    root.querySelectorAll('[data-dataset]').forEach((button) => button.addEventListener('click', () => {
      dataset = button.dataset.dataset;
      activeState().page = 1;
      syncDatasetButtons();
      renderList();
    }));
    root.querySelector('[data-game-search]').addEventListener('input', debounce((event) => { activeState().setQuery(event.target.value); renderList(); }, 220));
    root.querySelector('[data-tier-filter]').addEventListener('change', (event) => {
      activeState().setFilter(dataset === 'words' ? 'level' : 'difficulty', event.target.value);
      renderList();
    });
    return load(context);
  }

  NC.views.games = { render };
})(window.NC);
