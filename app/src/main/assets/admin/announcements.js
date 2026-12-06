const presets = [
  {
    "key": "lift",
    "label": "Lanovka mimo prevádzky",
    "category": "operation",
    "title": "Lanovka {name} mimo prevádzky",
    "text": "Ďakujeme za pochopenie.",
    "title_en": "{name} cable car out of service",
    "text_en": "Thank you for your understanding."
  },
  {
    "key": "tow",
    "label": "Vlek mimo prevádzky",
    "category": "operation",
    "title": "Vlek {name} mimo prevádzky",
    "text": "Ďakujeme za pochopenie.",
    "title_en": "{name} ski lift out of service",
    "text_en": "Thank you for your understanding."
  },
  {
    "key": "technical",
    "label": "Technická porucha",
    "category": "operation",
    "title": "Technická porucha",
    "text": "Na odstránení poruchy pracujeme. Ďakujeme za trpezlivosť.",
    "title_en": "Technical issue",
    "text_en": "We are working to resolve the issue. Thank you for your patience."
  },
  {
    "key": "weather",
    "label": "Nepriaznivé poveternostné podmienky",
    "category": "urgent",
    "title": "Nepriaznivé počasie",
    "text": "Prevádzka je dočasne obmedzená. Riaďte sa pokynmi personálu.",
    "title_en": "Adverse weather",
    "text_en": "Operations are temporarily limited. Please follow staff instructions."
  },
  {
    "key": "hours",
    "label": "Zmena otváracích hodín",
    "category": "info",
    "title": "Zmena otváracích hodín",
    "text": "Dnes máme otvorené od 9:00 do 16:00.",
    "title_en": "Opening hours update",
    "text_en": "Today we are open from 9:00 to 16:00."
  },
  {
    "key": "closed",
    "label": "Dočasne zatvorené",
    "category": "operation",
    "title": "Dočasne zatvorené",
    "text": "O opätovnom otvorení vás budeme informovať.",
    "title_en": "Temporarily closed",
    "text_en": "We will let you know when we reopen."
  },
  {
    "key": "cash",
    "label": "Platba možná iba v hotovosti",
    "category": "info",
    "title": "Platba iba v hotovosti",
    "text": "Platba kartou momentálne nie je možná. Ďakujeme za pochopenie.",
    "title_en": "Cash payments only",
    "text_en": "Card payments are currently unavailable. Thank you for your understanding."
  },
  {
    "key": "card",
    "label": "Platba možná iba kartou",
    "category": "info",
    "title": "Platba iba kartou",
    "text": "Ďakujeme za pochopenie.",
    "title_en": "Card payments only",
    "text_en": "Thank you for your understanding."
  },
  {
    "key": "urgent",
    "label": "Mimoriadne upozornenie",
    "category": "urgent",
    "title": "Mimoriadne upozornenie",
    "text": "Prosíme, riaďte sa pokynmi personálu.",
    "title_en": "Important notice",
    "text_en": "Please follow staff instructions."
  },
  {
    "key": "custom",
    "label": "Vlastný oznam",
    "category": "info",
    "title": "",
    "text": "",
    "title_en": "",
    "text_en": ""
  }
];

const labels = {
  sk: {
    title: 'Oznamy', create: 'Nový oznam', none: 'Zatiaľ žiadne oznamy', edit: 'Upraviť',
    duplicate: 'Duplikovať', remove: 'Odstrániť', confirm: 'Odstrániť tento oznam?',
    on: 'Aktivovať', off: 'Deaktivovať', active: 'Aktívny', inactive: 'Vypnutý', waiting: 'Mimo platnosti',
    urgent: 'Mimoriadny oznam', operation: 'Prevádzkový oznam', info: 'Informačný oznam', exclusive: 'Výhradné',
    interleave: 'Medzi obsahom', since: 'Od aktivovania', until: 'do vypnutia',
    headline: 'Nadpis', text: 'Doplňujúci text', headlineEn: 'Nadpis (EN)', textEn: 'Doplňujúci text (EN)',
    category: 'Kategória', mode: 'Režim', seconds: 'Dĺžka zobrazenia (sekundy)', every: 'Počet položiek medzi zobrazeniami',
    starts: 'Platnosť od', ends: 'Platnosť do', save: 'Uložiť oznam', cancel: 'Zrušiť',
    editTitle: 'Upraviť oznam', back: 'Späť', template: 'Šablóna', useTemplate: 'Použiť šablónu',
    place: 'Názov lanovky alebo vleku', placeExample: 'Napr. Nová hoľa', english: 'Anglická verzia',
    dates: 'Prázdne termíny: od aktivovania do vypnutia.', enable: 'Aktivovať oznam',
    rules: 'Pravidlá prehrávania', ruleText: 'Výhradné oznamy nahradia reklamy. Oznamy medzi obsahom čakajú na koniec položky. Bez reklám sa zobrazujú priebežne.',
    missing: 'Doplňte nadpis.', invalidDate: 'Skontrolujte platnosť oznamu.',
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
    editTitle: 'Edit announcement', back: 'Back', template: 'Template', useTemplate: 'Use template',
    place: 'Cable car or ski lift name', placeExample: 'e.g. Nová hoľa', english: 'English version',
    dates: 'Blank dates: from activation until disabled.', enable: 'Activate announcement',
    rules: 'Playback rules', ruleText: 'Exclusive announcements replace ads. Interleaved announcements wait for the current item to end. Without ads, announcements play continuously.',
    missing: 'Enter a title.', invalidDate: 'Check the validity dates.',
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
  let editing = false;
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
    editing = true;
    const head = make('header', '', 'playback-heading notice-heading');
    head.append(make('h1', t(row.id ? 'editTitle' : 'create')), button(t('back'), () => {
      editing = false;
      render();
    }));
    const layout = make('div', '', 'notice-editor');
    const form = make('form', '', 'notice-panel');
    const fields = make('div', '', 'notice-fields');
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    const localDate = value => {
      if (!value) return '';
      const date = new Date(value);
      return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
    };
    function input(parent, key, title, type, value, options = {}) {
      const field = make('label', title, 'field');
      const control = make(type === 'textarea' || type === 'select' ? type : 'input');
      if (control.tagName === 'INPUT') control.type = type;
      for (const [option, text] of options.choices || []) {
        const part = make('option', text);
        part.value = option;
        control.append(part);
      }
      control.name = key;
      control.value = value;
      const { choices, wide, ...attributes } = options;
      if (wide) field.classList.add('notice-wide');
      Object.assign(control, attributes);
      field.append(control);
      parent.append(field);
      return control;
    }
    function details(parent, label, cls = 'notice-wide') {
      const section = make('details', '', cls);
      section.append(make('summary', label));
      parent.append(section);
      return section;
    }
    const presetPanel = make('div', '', 'notice-presets');
    if (!row.id) form.append(presetPanel);
    input(fields, 'title', t('headline') + ':', 'text', row.title, { maxLength: 80, required: true, wide: true });
    input(fields, 'text', t('text') + ':', 'textarea', row.text, { maxLength: 320, wide: true });
    const translation = details(fields, t('english'));
    translation.open = Boolean(row.titleEn || row.textEn);
    const english = make('div', '', 'notice-english');
    translation.append(english);
    input(english, 'titleEn', t('headlineEn') + ':', 'text', row.titleEn, { maxLength: 80 });
    input(english, 'textEn', t('textEn') + ':', 'textarea', row.textEn, { maxLength: 320 });
    input(fields, 'category', t('category') + ':', 'select', row.category,
      { choices: ['info', 'operation', 'urgent'].map(key => [key, t(key)]) });
    const mode = input(fields, 'mode', t('mode') + ':', 'select', row.mode,
      { choices: ['interleave', 'exclusive'].map(key => [key, t(key)]) });
    const frequency = input(fields, 'every', t('every') + ':', 'number', row.every, { min: 1, max: 100, required: true });
    const length = input(fields, 'seconds', t('seconds') + ':', 'number', row.seconds, { min: 5, max: 300, required: true });
    function updateMode() {
      const interleaved = mode.value === 'interleave';
      frequency.parentElement.hidden = !interleaved;
      length.parentElement.classList.toggle('notice-wide', !interleaved);
    }
    mode.addEventListener('change', updateMode);
    updateMode();
    input(fields, 'starts', t('starts') + ':', 'datetime-local', localDate(row.starts));
    input(fields, 'ends', t('ends') + ':', 'datetime-local', localDate(row.ends));
    fields.append(make('p', `${t('dates')} ${zone}`, 'notice-muted notice-wide'));
    const enable = make('label', '', 'field notice-enable notice-wide');
    const checkbox = make('input');
    checkbox.type = 'checkbox';
    checkbox.setAttribute('role', 'switch');
    checkbox.checked = row.enabled;
    enable.append(checkbox, make('span', t('enable')));
    fields.append(enable);
    details(fields, t('rules'), 'notice-muted notice-wide').append(make('p', t('ruleText')));

    const preview = make('aside', '', 'notice-preview');
    const frame = make('iframe');
    frame.title = t('preview');
    frame.setAttribute('sandbox', 'allow-same-origin');
    const status = make('p', '', 'notice-muted');
    status.setAttribute('role', 'status');
    preview.append(make('h2', t('preview')), frame, status);
    const values = form.elements;
    function updatePreview() {
      const title = values.title.value.trim();
      status.textContent = title ? '' : t('missing');
      const escape = value => make('span', value).innerHTML;
      const category = values.category.value;
      const icon = category === 'info' ? '<circle cx="12" cy="12" r="10"/>' : '<path d="M12 2 1 21h22Z"/>';
      const text = (tag, key, lang) => values[key].value.trim()
        ? `<${tag} lang="${lang}">${escape(values[key].value.trim())}</${tag}>` : '';
      const kind = { info: 'Informačný', operation: 'Prevádzkový', urgent: 'Mimoriadny' }[category];
      const bilingual = values.titleEn.value.trim() ? 'notice-languages--bilingual' : '';
      frame.srcdoc = title ? `<!doctype html><html lang="sk"><meta charset="utf-8">
        <link rel="stylesheet" href="/notices/notice.css"><body class="notice-screen notice-screen--${category}">
        <main class="notice-board"><header><img src="/assets/parksnow-logo-dark.svg" alt="ParkSnow Donovaly">
        <span class="notice-kind"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 8v5m0 3v.01"/>${icon}</svg>${kind}</span></header>
        <div class="notice-languages ${bilingual}"><section class="notice-copy"><div class="notice-titles">
        ${text('h1', 'title', 'sk')}${text('h2', 'titleEn', 'en')}</div>
        <div class="notice-information">${text('p', 'text', 'sk')}${text('p', 'textEn', 'en')}</div></section></div>
        <footer>PARK SNOW Donovaly</footer></main></body></html>` : '<!doctype html><html></html>';
    }
    if (!row.id) {
      const template = input(presetPanel, 'preset', t('template'), 'select', 'custom', {
        choices: [presets.at(-1), ...presets.slice(0, -1)].map(preset =>
          [preset.key, language() === 'sk' ? preset.label : preset.title_en.replace('{name}', '').trim() || 'Custom announcement']),
      });
      const place = input(presetPanel, 'place', t('place'), 'text', '', { maxLength: 40, placeholder: t('placeExample') });
      const selected = () => presets.find(preset => preset.key === template.value);
      function updateTemplate() {
        place.parentElement.hidden = !selected().title.includes('{name}');
        place.setCustomValidity('');
      }
      template.addEventListener('change', updateTemplate);
      place.addEventListener('input', () => place.setCustomValidity(''));
      updateTemplate();
      presetPanel.append(button(t('useTemplate'), () => {
        const preset = selected();
        if (preset.key === 'custom') return;
        const name = place.value.trim();
        if (preset.title.includes('{name}') && !name) {
          place.setCustomValidity(t('place'));
          place.reportValidity();
          return;
        }
        for (const [key, value] of Object.entries({
          title: preset.title, text: preset.text, titleEn: preset.title_en, textEn: preset.text_en,
        })) values[key].value = value.replace('{name}', () => name);
        values.category.value = preset.category;
        updatePreview();
      }));
    }
    let previewTimer;
    form.addEventListener('input', event => {
      if (['starts', 'ends'].includes(event.target.name)) {
        values.starts.setCustomValidity('');
        values.ends.setCustomValidity('');
      }
      if (!['title', 'text', 'titleEn', 'textEn', 'category'].includes(event.target.name)) return;
      clearTimeout(previewTimer);
      previewTimer = setTimeout(updatePreview, 140);
    });
    const save = make('button', t('save'));
    save.type = 'submit';
    const warning = make('p', '', 'error');
    warning.setAttribute('role', 'alert');
    warning.hidden = true;
    form.append(fields, warning, save);
    form.addEventListener('submit', async event => {
      event.preventDefault();
      if (save.disabled) return;
      const data = {};
      for (const key of ['title', 'titleEn', 'text', 'textEn', 'category', 'mode', 'starts', 'ends']) data[key] = values[key].value.trim();
      for (const key of ['starts', 'ends']) {
        if (data[key]) {
          const date = new Date(data[key]);
          if (localDate(date) !== data[key]) {
            values[key].setCustomValidity(t('invalidDate'));
            values[key].reportValidity();
            return;
          }
          data[key] = date.toISOString();
        }
      }
      if (data.starts && data.ends && data.ends <= data.starts) {
        values.ends.setCustomValidity(t('invalidDate'));
        values.ends.reportValidity();
        return;
      }
      data.seconds = Number(values.seconds.value);
      data.every = Number(values.every.value);
      data.enabled = checkbox.checked;
      const run = generation;
      save.disabled = true;
      warning.hidden = true;
      try {
        await request(row.id ? '/announcements/' + row.id : '/announcements', row.id ? 'PUT' : 'POST', data);
        if (run === generation && form.isConnected) {
          editing = false;
          void perform(async () => {});
        }
      } catch {
        warning.textContent = t('failed');
        warning.hidden = false;
      } finally {
        save.disabled = false;
      }
    });
    layout.append(form, preview);
    root.replaceChildren(head, layout);
    updatePreview();
    window.scrollTo(0, 0);
  }

  function render() {
    if (!open || editing) return;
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
      if (!visible || !authenticated) editing = false;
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
