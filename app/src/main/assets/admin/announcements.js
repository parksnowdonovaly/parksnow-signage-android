const labels = {
  sk: {
    title: 'Oznamy', create: 'Nový oznam', none: 'Zatiaľ žiadne oznamy', edit: 'Upraviť',
    duplicate: 'Duplikovať', remove: 'Odstrániť', confirm: 'Odstrániť tento oznam?',
    on: 'Aktivovať', off: 'Deaktivovať', active: 'Aktívny', inactive: 'Vypnutý', waiting: 'Mimo platnosti',
    urgent: 'Mimoriadny', operation: 'Prevádzkový', info: 'Informačný', exclusive: 'Výhradné',
    interleave: 'Medzi obsahom', since: 'Od aktivovania', until: 'do vypnutia',
    headline: 'Nadpis', text: 'Text', headlineEn: 'Anglický nadpis', textEn: 'Anglický text',
    category: 'Kategória', mode: 'Režim', seconds: 'Dĺžka zobrazenia (s)', every: 'Počet položiek medzi oznamami',
    starts: 'Začiatok platnosti', ends: 'Koniec platnosti', save: 'Uložiť oznam', cancel: 'Zrušiť',
    preview: 'Náhľad', failed: 'Oznam sa nepodarilo spracovať. Skontrolujte údaje a pripojenie.',
  },
  en: {
    title: 'Announcements', create: 'New announcement', none: 'No announcements yet', edit: 'Edit',
    duplicate: 'Duplicate', remove: 'Delete', confirm: 'Delete this announcement?',
    on: 'Activate', off: 'Deactivate', active: 'Active', inactive: 'Disabled', waiting: 'Outside validity',
    urgent: 'Urgent', operation: 'Operational', info: 'Informational', exclusive: 'Exclusive',
    interleave: 'Between content', since: 'From activation', until: 'until disabled',
    headline: 'Title', text: 'Text', headlineEn: 'English title', textEn: 'English text',
    category: 'Category', mode: 'Mode', seconds: 'Display duration (s)', every: 'Items between announcements',
    starts: 'Valid from', ends: 'Valid until', save: 'Save announcement', cancel: 'Cancel',
    preview: 'Preview', failed: 'Could not process the announcement. Check the fields and connection.',
  },
};
const make = (tag, text, cls) => {
  const node = document.createElement(tag);
  if (text) node.textContent = text;
  if (cls) node.className = cls;
  return node;
};

export function mountAnnouncements(root, request, language) {
  let open = false;
  let previousLanguage;
  let rows = [];
  let generation = 0;
  let busy = false;
  let error = false;
  const t = key => labels[language()][key];
  const button = (text, action, cls = 'secondary') => {
    const control = make('button', text, cls);
    control.type = 'button';
    control.addEventListener('click', action);
    control.disabled = busy;
    return control;
  };
  const blank = () => ({ title: '', titleEn: '', text: '', textEn: '', category: 'info',
    mode: 'interleave', seconds: 15, every: 3, enabled: false, starts: '', ends: '' });

  async function perform(action) {
    if (busy) return;
    const run = generation;
    busy = true;
    error = false;
    try {
      await action();
      const result = await request('/announcements');
      if (run === generation) rows = result.notices;
    } catch {
      if (run === generation) error = true;
    } finally {
      if (run === generation) {
        busy = false;
        render();
      }
    }
  }

  function displayDate(value) {
    return new Intl.DateTimeFormat(language(), { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
  }

  function edit(row) {
    const dialog = make('dialog', '', 'media-dialog notice-editor');
    const form = make('form', '', 'content-stack');
    const fields = make('div', '', 'fields');
    function input(key, title, type, value, options = {}) {
      const field = make('label', t(title), 'field');
      const control = make(type === 'textarea' || type === 'select' ? type : 'input');
      if (control.tagName === 'INPUT') control.type = type;
      for (const [option, text] of options.choices || []) {
        const part = make('option', t(text));
        part.value = option;
        control.append(part);
      }
      control.name = key;
      control.value = value;
      Object.assign(control, Object.fromEntries(Object.entries(options).filter(([option]) => option !== 'choices')));
      field.append(control);
      fields.append(field);
    }
    const localDate = value => {
      if (!value) return '';
      const date = new Date(value);
      return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
    };
    input('title', 'headline', 'text', row.title, { maxLength: 80, required: true });
    input('titleEn', 'headlineEn', 'text', row.titleEn, { maxLength: 80 });
    input('text', 'text', 'textarea', row.text, { maxLength: 320 });
    input('textEn', 'textEn', 'textarea', row.textEn, { maxLength: 320 });
    input('category', 'category', 'select', row.category, { choices: ['urgent', 'operation', 'info'].map(x => [x, x]) });
    input('mode', 'mode', 'select', row.mode, { choices: ['exclusive', 'interleave'].map(x => [x, x]) });
    input('seconds', 'seconds', 'number', row.seconds, { min: 5, max: 300, required: true });
    input('every', 'every', 'number', row.every, { min: 1, max: 100, required: true });
    input('starts', 'starts', 'datetime-local', localDate(row.starts));
    input('ends', 'ends', 'datetime-local', localDate(row.ends));
    const preview = make('div', '', 'notice-preview');
    preview.setAttribute('aria-label', t('preview'));
    const photo = make('img');
    photo.src = '/assets/parksnow-logo-dark.svg';
    photo.alt = 'ParkSnow Donovaly';
    const brand = make('header');
    const kind = make('span');
    brand.append(photo, kind);
    const copy = make('div');
    preview.append(brand, copy);
    function updatePreview() {
      const values = form.elements;
      copy.replaceChildren();
      kind.textContent = t(values.category.value);
      preview.dataset.category = values.category.value;
      for (const [tag, value] of [['h2', values.title.value], ['h3', values.titleEn.value],
        ['p', values.text.value], ['p', values.textEn.value]]) if (value) copy.append(make(tag, value));
    }
    form.addEventListener('input', updatePreview);
    const actions = make('div', '', 'actions');
    const save = make('button', t('save'));
    save.type = 'submit';
    actions.append(button(t('cancel'), () => dialog.close()), save);
    form.append(fields, preview, actions);
    form.addEventListener('submit', event => {
      event.preventDefault();
      const data = Object.fromEntries(new FormData(form));
      for (const key of ['starts', 'ends']) data[key] = data[key] ? new Date(data[key]).toISOString() : '';
      data.seconds = Number(data.seconds);
      data.every = Number(data.every);
      data.enabled = row.enabled;
      dialog.close();
      void perform(() => request(row.id ? '/announcements/' + row.id : '/announcements', row.id ? 'PUT' : 'POST', data));
    });
    dialog.addEventListener('close', () => dialog.remove(), { once: true });
    dialog.append(make('h2', t(row.id ? 'edit' : 'create')), form);
    root.append(dialog);
    updatePreview();
    dialog.showModal();
  }

  function render() {
    if (!open) return;
    const head = make('header', '', 'playback-heading');
    const add = button(t('create'), () => edit(blank()), '');
    add.prepend(document.getElementById('icon-plus').content.cloneNode(true));
    add.classList.add('with-icon');
    head.append(make('h1', t('title')), add);
    root.replaceChildren(head);
    if (error) {
      const warning = make('p', t('failed'), 'error');
      warning.setAttribute('role', 'alert');
      root.append(warning);
    }
    if (!rows.length) root.append(make('div', t('none'), 'panel'));
    const now = Date.now();
    for (const row of rows) {
      const panel = make('article', '', 'panel notice-row');
      const details = make('div');
      details.append(make('h2', row.title), make('p', `${t(row.category)} · ${t(row.mode)}`),
        make('p', `${row.starts ? displayDate(row.starts) : t('since')} – ${row.ends ? displayDate(row.ends) : t('until')}`));
      const active = row.enabled && (!row.starts || Date.parse(row.starts) <= now) && (!row.ends || now < Date.parse(row.ends));
      const state = make('span', t(active ? 'active' : row.enabled ? 'waiting' : 'inactive'), 'status');
      if (active) state.dataset.state = 'online';
      const actions = make('div', '', 'actions');
      actions.append(button(t(row.enabled ? 'off' : 'on'), () => perform(() =>
        request('/announcements/' + row.id, 'PUT', { ...row, enabled: !row.enabled })), row.enabled ? 'secondary' : ''),
      button(t('edit'), () => edit(row)),
      button(t('duplicate'), () => perform(() => request('/announcements', 'POST',
        { ...row, enabled: false, starts: '', ends: '' }))),
      button(t('remove'), () => {
        if (window.confirm(t('confirm'))) void perform(() => request('/announcements/' + row.id, 'DELETE'));
      }, 'danger'));
      panel.append(details, state, actions);
      root.append(panel);
    }
  }

  return {
    show(visible, authenticated) {
      const entering = visible && !open;
      open = visible;
      if (!authenticated) {
        rows = [];
        error = false;
        busy = false;
        generation++;
        root.replaceChildren();
      }
      if (entering) {
        render();
        void perform(async () => {});
      } else if (open && previousLanguage !== language()) render();
      previousLanguage = language();
    },
  };
}
