import { showAddContent, showClockPreview } from '/assets/add-content.js';
import { playbackButtons } from '/assets/device.js';
const words = {
  sk: {
    legacyReview: 'Staré playlisty boli prevedené. Položky so starým harmonogramom sú vypnuté; skontrolujte ich platnosť a aktivujte ich.', addContent: 'Pridať obsah', playbackOverview: 'Prehľad prehrávania', countMedia: 'Počet položiek', actionsMedia: 'Akcie', formatMedia: 'Formát', editMedia: 'Upraviť', cancelMedia: 'Zrušiť', availability: 'Platnosť', always: 'Bez obmedzenia', activeMedia: 'Zapnuté', inactiveMedia: 'Vypnuté', media: 'Médiá', needToken: 'Prihláste sa do ParkSnow.',
    loadingContent: 'Načítavam obsah…', upload: 'Nahrať médiá', drop: 'Presuňte sem videá alebo obrázky',
    search: 'Hľadať podľa názvu', all: 'Všetky formáty', images: 'Obrázky', videos: 'Videá',
    title: 'Názov', enabled: 'Aktívne', from: 'Platnosť od', until: 'Platnosť do',
    save: 'Uložiť', delete: 'Odstrániť', preview: 'Načítať náhľad', empty: 'Žiadne položky.',
    saved: 'Zmeny uložené.', deleted: 'Položka odstránená.', uploaded: 'Nahraté súbory',
    deleteMedia: 'Odstrániť toto médium z úložiska?', duration: 'Dĺžka obrázka (s)', up: 'Posunúť vyššie',
    down: 'Posunúť nižšie', reload: 'Načítať zo zariadenia', start: 'Začiatok', end: 'Koniec', days: 'Dni v týždni',
    weekdays: ['Po', 'Ut', 'St', 'Št', 'Pi', 'So', 'Ne'],
    invalid_input: 'Skontrolujte názvy, trvanie, dni a rozsahy dátumov a časov.',
    storage_limit: 'Súbor presahuje limit úložiska alebo povinnú rezervu.',
    invalid_media: 'Súbor je neúplný, poškodený alebo nemá podporovaný formát.',
    video_track_missing: 'Súbor nemá čitateľnú obrazovú stopu. Skontrolujte, či obsahuje video, nie iba zvuk.',
    video_inspection_failed: 'TV nedokázala prečítať video. Podrobnosť nájdete v Nastaveniach → Diagnostika; nemusí ísť o poškodený súbor.',
    program_changed: 'Program sa medzičasom zmenil. Načítajte aktuálnu verziu.',
    upload_busy: 'Zariadenie už spracúva nahrávanie. Skúste znova.',
    preview_unavailable: 'Náhľad pre toto médium nie je dostupný.',
    preview_busy: 'Zariadenie spracúva iné náhľady. Skúste znova.',
    unavailable: 'Požiadavka zlyhala. Skontrolujte spojenie a skúste znova.',
  },
  en: {
    legacyReview: 'Legacy playlists were converted. Scheduled items are disabled; review their availability and enable them.',
    addContent: 'Add content', playbackOverview: 'Playback overview', countMedia: 'Items', actionsMedia: 'Actions', formatMedia: 'Format', editMedia: 'Edit', cancelMedia: 'Cancel', availability: 'Availability', always: 'Any date', activeMedia: 'Enabled media', inactiveMedia: 'Inactive media', media: 'Media', needToken: 'Sign in to ParkSnow.',
    loadingContent: 'Loading content…', upload: 'Upload media', drop: 'Drop videos or images here',
    search: 'Search by name', all: 'All formats', images: 'Images', videos: 'Videos',
    title: 'Name', enabled: 'Active', from: 'Valid from', until: 'Valid until',
    save: 'Save', delete: 'Delete', preview: 'Load preview', empty: 'No items.',
    saved: 'Changes saved.', deleted: 'Item deleted.', uploaded: 'Files uploaded',
    deleteMedia: 'Delete this media from storage?', duration: 'Image duration (s)', up: 'Move up',
    down: 'Move down', reload: 'Reload from device', start: 'Start', end: 'End', days: 'Days of week', weekdays: ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'],
    invalid_input: 'Check names, durations, days, date ranges and time ranges.',
    storage_limit: 'The file exceeds the storage limit or minimum free space.',
    invalid_media: 'The file is incomplete, damaged or its format is unsupported.',
    video_track_missing: 'No readable video track. Check that the file contains video, not only audio.',
    video_inspection_failed: 'The TV could not inspect the video. See Settings → Diagnostics; the file may still be valid.',
    program_changed: 'The program changed. Reload the latest version.',
    upload_busy: 'The device is processing another upload. Try again.',
    preview_unavailable: 'A preview is unavailable for this item.',
    preview_busy: 'The device is processing other previews. Try again.',
    unavailable: 'The request failed. Check the connection and try again.',
  },
};

export function contentText(language, key) {
  return words[language][key];
}

const el = (tag, text, className) => {
  const node = document.createElement(tag);
  if (text) node.textContent = text;
  if (className) node.className = className;
  return node;
};

const button = (text, action, className = 'secondary') => {
  const node = el('button', text, className);
  node.type = 'button';
  node.addEventListener('click', action);
  return node;
};

function mediaIcon(control, name, iconOnly = false) {
  const icon = document.getElementById('icon-' + name).content.cloneNode(true);
  if (iconOnly) {
    control.setAttribute('aria-label', control.textContent);
    control.title = control.textContent;
    control.replaceChildren(icon);
  } else {
    control.prepend(icon);
  }
  control.classList.add('with-icon');
  return control;
}

function field(label, value, type, change) {
  const wrapper = el('label', label, 'field');
  const input = el('input');
  input.type = type;
  if (type === 'checkbox') input.checked = value;
  else input.value = value;
  if (type === 'text') input.maxLength = 160;
  input.addEventListener('input', () => change(type === 'checkbox' ? input.checked : input.value));
  wrapper.append(input);
  return wrapper;
}

function select(label, value, options, change) {
  const wrapper = el('label', label, 'field');
  const control = el('select');
  for (const [id, title] of options) {
    const option = el('option', title);
    option.value = id;
    control.append(option);
  }
  control.value = value;
  control.addEventListener('change', () => change(control.value));
  wrapper.append(control);
  return wrapper;
}

export function mountContent(root, { request, uploadRequest, language }) {
  let tab = '';
  let connected = false;
  let shownLanguage;
  let media;
  let program;
  let loadId = 0;
  let search = '';
  let type = '';
  let message = '';
  let messageIsError = false;
  let uploadInfo;
  let activeUpload;
  let working = false;
  let previewUrls = [];
  let uploadFailures = [];
  const t = key => contentText(language(), key) ?? contentText(language(), 'unavailable');

  function notify(text, error = false) {
    message = text;
    messageIsError = error;
    const node = root.querySelector('.content-message');
    if (node) {
      node.textContent = message;
      node.classList.toggle('error', error);
    }
  }

  function errorText(error) {
    return t(error.message);
  }

  async function load() {
    const nonce = ++loadId;
    working = true;
    render();
    try {
      const [library, nextProgram] = await Promise.all([request('/media'), request('/program')]);
      if (nonce !== loadId) return;
      media = library.media;
      program = nextProgram;
      notify(program.legacyScheduleReview ? t('legacyReview') : '', program.legacyScheduleReview);
    } catch (error) {
      if (nonce === loadId) notify(errorText(error), true);
    } finally {
      if (nonce === loadId) {
        working = false;
        render();
      }
    }
  }

  async function upload(files) {
    if (uploadInfo || !files.length) return;
    const nonce = loadId;
    let succeeded = 0;
    uploadFailures = [];
    uploadInfo = { name: '', current: 0, total: files.length, percent: 0 };
    render();
    for (const file of files) {
      if (nonce !== loadId) break;
      uploadInfo.current++;
      uploadInfo.name = file.name;
      uploadInfo.percent = 0;
      paintUpload();
      try {
        activeUpload = uploadRequest(file, percent => {
          if (nonce !== loadId) return;
          uploadInfo.percent = percent;
          paintUpload();
        });
        const saved = await activeUpload.promise;
        if (nonce !== loadId) break;
        media.push(saved);
        succeeded++;
      } catch (error) {
        if (nonce !== loadId) break;
        uploadFailures.push(`${file.name} · ${errorText(error)}`);
      }
    }
    if (nonce !== loadId) return;
    activeUpload = undefined;
    uploadInfo = undefined;
    notify(`${t('uploaded')}: ${succeeded}/${files.length}`, uploadFailures.length > 0);
    render();
  }

  function paintUpload() {
    const progress = root.querySelector('progress');
    const caption = root.querySelector('.progress-caption');
    if (progress) progress.value = uploadInfo.percent;
    if (caption) caption.textContent = `${uploadInfo.current}/${uploadInfo.total} · ${uploadInfo.name}`;
  }

  function mediaView() {
    const area = el('div', undefined, 'content-stack');
    const drop = el('div', undefined, 'media-upload');
    const picker = el('input');
    picker.type = 'file';
    picker.accept = 'video/mp4,image/jpeg,image/png,image/webp,.mp4,.jpg,.jpeg,.png,.webp';
    picker.multiple = true;
    picker.disabled = Boolean(uploadInfo);
    picker.addEventListener('change', () => upload([...picker.files]));
    picker.hidden = true;
    const uploadButton = mediaIcon(button(t('addContent'), () => showAddContent({ language, upload, request,
      onClock: item => { media.push(item); notify(t('saved')); render(); } }), ''), 'plus');
    uploadButton.disabled = Boolean(uploadInfo);
    drop.append(uploadButton, el('span', t('drop')), picker);
    drop.addEventListener('dragover', event => {
      event.preventDefault();
      drop.classList.add('drag-over');
    });
    drop.addEventListener('dragleave', () => drop.classList.remove('drag-over'));
    drop.addEventListener('drop', event => {
      event.preventDefault();
      drop.classList.remove('drag-over');
      upload([...event.dataTransfer.files]);
    });
    area.append(drop);
    if (uploadInfo) {
      const progress = el('progress');
      progress.max = 100;
      progress.setAttribute('aria-label', t('upload'));
      area.append(el('p', '', 'progress-caption'), progress);
    }
    if (uploadFailures.length) {
      const errors = el('ul', '', 'error');
      for (const failure of uploadFailures) errors.append(el('li', failure));
      area.append(errors);
    }
    const filters = el('div', '', 'fields');
    const grid = el('div', '', 'media-grid');
    function list() {
      grid.replaceChildren();
      const names = search.toLocaleLowerCase(language());
      const shown = media.filter(item => (!type || item.mimeType.startsWith(type)) &&
        item.title.toLocaleLowerCase(language()).includes(names));
      for (const [enabled, title] of [[true, 'activeMedia'], [false, 'inactiveMedia']]) {
        const section = el('section', '', 'media-section');
        const entries = shown.filter(item => item.enabled === enabled);
        const summary = el('header', '', 'media-section-heading');
        summary.append(el('h2', t(title)), el('span', `${t('countMedia')}: ${entries.length}`));
        section.append(summary);
        if (entries.length) {
          const columns = el('div', '', 'media-columns');
          columns.setAttribute('aria-hidden', 'true');
          for (const key of ['title', 'availability', 'formatMedia', 'enabled', 'actionsMedia']) {
            columns.append(el('span', t(key)));
          }
          section.append(columns);
        }
        if (!entries.length) section.append(el('p', t('empty')));
        for (const item of entries) section.append(mediaCard(item));
        grid.append(section);
      }
    }
    filters.append(field(t('search'), search, 'search', value => { search = value; list(); }),
      select(t('media'), type, [['', t('all')], ['image/', t('images')], ['video/', t('videos')], ['application/x-parksnow-clock', language() === 'sk' ? 'Hodiny' : 'Clock']],
        value => { type = value; list(); }));
    const reload = button(t('reload'), load); reload.disabled = working || Boolean(uploadInfo); filters.append(reload);
    area.append(filters, grid);
    list();
    return area;
  }

  function mediaCard(item) {
    const card = el('article', '', 'media-row');
    card.dataset.mediaId = item.id;
    card.draggable = !working && !uploadInfo;
    card.addEventListener('dragstart', event => { draggedMedia = item.id; event.dataTransfer.setData('text/plain', item.id); });
    card.addEventListener('dragend', () => { draggedMedia = undefined; });
    card.addEventListener('dragover', event => { if (draggedMedia) event.preventDefault(); });
    card.addEventListener('drop', event => {
      if (!draggedMedia) return;
      event.preventDefault(); event.stopPropagation();
      const from = media.findIndex(row => row.id === draggedMedia), to = media.indexOf(item);
      draggedMedia = undefined; moveMedia(from, to);
    });
    const editable = { title: item.title, enabled: item.enabled, from: item.from, until: item.until,
      seconds: item.seconds, days: item.days, start: item.start, end: item.end, order: item.order };
    const fields = el('div', '', 'fields');
    fields.append(field(t('title'), item.title, 'text', value => { editable.title = value; }),
      field(t('from'), item.from, 'date', value => { editable.from = value; }),
      field(t('until'), item.until, 'date', value => { editable.until = value; }));
    if (item.kind === 'clock' || item.mimeType.startsWith('image/')) {
      const duration = field(item.kind === 'clock' ? (language() === 'sk' ? 'Dĺžka zobrazenia (sekundy)' : 'Display duration (seconds)') : t('duration'), item.seconds || 8, 'number', value => { editable.seconds = Number(value); });
      duration.querySelector('input').min = 1; duration.querySelector('input').max = 300; fields.append(duration);
    }
    fields.append(field(t('start'), item.start || '', 'time', value => { editable.start = value; }),
      field(t('end'), item.end || '', 'time', value => { editable.end = value; }));
    const days = el('fieldset', '', 'days'); days.append(el('legend', t('days')));
    t('weekdays').forEach((day, offset) => {
      days.append(field(day, (editable.days || [1,2,3,4,5,6,7]).includes(offset + 1), 'checkbox', checked => {
        const selected = editable.days || [1,2,3,4,5,6,7];
        editable.days = checked ? [...selected, offset + 1] : selected.filter(value => value !== offset + 1);
      }));
    });
    fields.append(days, el('p', language() === 'sk' ? 'Prázdny začiatok aj koniec: celý deň. Nočný interval patrí ku dňu začiatku.' : 'Leave both times empty for all day. Overnight intervals belong to their starting day.'));
    const preview = el('div', '', 'preview');
    preview.append(mediaIcon(button(t('preview'), async event => {
      if (item.kind === 'clock') { showClockPreview(language()); return; }
      const trigger = event.currentTarget;
      trigger.disabled = true;
      const nonce = loadId;
      try {
        const response = await request(`/media/${item.id}/preview`, 'GET', undefined, true);
        const blob = await response.blob();
        if (!trigger.isConnected || nonce !== loadId) return;
        const details = [];
        const width = Number(response.headers.get('X-Media-Width'));
        const height = Number(response.headers.get('X-Media-Height'));
        const duration = Number(response.headers.get('X-Media-Duration-Ms'));
        if (width > 0 && height > 0) details.push(`${width} × ${height}`);
        if (duration > 0) details.push(`${new Intl.NumberFormat(language(), { maximumFractionDigits: 1 }).format(duration / 1000)} s`);
        if (details.length) info.textContent += ' · ' + details.join(' · ');
        const url = URL.createObjectURL(blob);
        previewUrls.push(url);
        const image = el('img');
        image.src = url;
        image.alt = item.title;
        preview.replaceChildren(image);
      } catch (error) {
        if (nonce === loadId) notify(errorText(error), true);
      } finally {
        trigger.disabled = false;
      }
    }), 'preview', true));
    const metadata = item.details || {};
    const info = el('p', [item.mimeType, `${(item.bytes / 1024 ** 2).toFixed(1)} MiB`,
      metadata.width > 0 ? `${metadata.width} × ${metadata.height}` : '',
      metadata.durationMs > 0 ? `${(metadata.durationMs / 1000).toFixed(1)} s` : ''].filter(Boolean).join(' · '), 'media-info');
    if (item.kind === 'clock') info.textContent = `${language() === 'sk' ? 'Hodiny' : 'Clock'} · ${item.seconds || 10} s`;
    const details = el('div', '', 'media-details');
    details.append(preview, el('strong', item.title), info);
    const availability = el('div', '', 'media-availability');
    const dates = [item.from, item.until].map(value => value || '…');
    availability.append(el('strong', item.from || item.until ? dates.join(' → ') : t('always')));
    availability.append(el('small', [(item.days || [1,2,3,4,5,6,7]).map(day => t('weekdays')[day - 1]).join(' · '), item.start && item.end ? `${item.start}–${item.end}` : ''].filter(Boolean).join(' / ')));
    const dialog = el('dialog', '', 'media-dialog');
    const heading = el('h2', t('editMedia'));
    heading.id = 'edit-' + item.id;
    dialog.setAttribute('aria-labelledby', heading.id);
    const dialogActions = el('div', '', 'actions');
    dialogActions.append(button(t('delete'), async () => {
      if (window.confirm(t('deleteMedia'))) {
        dialog.close();
        await mutateMedia(item, 'DELETE');
      }
    }, 'danger'), button(t('cancelMedia'), () => dialog.close()),
    button(t('save'), async () => {
      dialog.close();
      await mutateMedia(item, 'PUT', editable);
    }, ''));
    dialog.append(heading, fields, dialogActions);
    const toggle = button(t('enabled'), () => mutateMedia(item, 'PUT', { ...editable, title: item.title,
      from: item.from, until: item.until, enabled: !item.enabled }), 'media-toggle');
    toggle.setAttribute('role', 'switch');
    toggle.setAttribute('aria-checked', String(item.enabled));
    toggle.setAttribute('aria-label', `${t('enabled')} · ${item.title}`);
    const actions = el('div', '', 'actions media-actions');
    actions.append(mediaIcon(button(t('editMedia'), () => dialog.showModal()), 'edit', true));
    const download = button(language() === 'sk' ? 'Stiahnuť' : 'Download', async () => {
      let writable;
      try {
        if (window.showSaveFilePicker) {
          const handle = await window.showSaveFilePicker({ suggestedName: item.title.replace(/[\\/:*?"<>|]/g, '_') + '.' + item.id.split('.').at(-1) });
          writable = await handle.createWritable();
        } else if (item.bytes > 128 * 1024 ** 2) {
          throw new Error('large_download');
        }
        download.disabled = true;
        const response = await request(`/media/${item.id}/file`, 'GET', undefined, true);
        if (writable) { await response.body.pipeTo(writable); writable = undefined; }
        else {
          const url = URL.createObjectURL(await response.blob());
          const link = el('a'); link.href = url; link.download = item.id; link.click();
          setTimeout(() => URL.revokeObjectURL(url), 1000);
        }
      } catch (error) {
        if (writable) await writable.abort().catch(() => {});
        if (error.name !== 'AbortError') notify(error.message === 'large_download'
          ? (language() === 'sk' ? 'Na stiahnutie veľkého súboru použite Chrome alebo Edge s prístupom na uloženie súboru.' : 'For large downloads use Chrome or Edge with file saving access.') : errorText(error), true);
      } finally { download.disabled = false; }
    });
    if (item.kind !== 'clock') actions.append(mediaIcon(download, 'download', true));
    {
      const index = media.indexOf(item);
      const up = button('↑', () => moveMedia(index, index - 1)); up.title = t('up'); up.setAttribute('aria-label', t('up')); up.disabled = index === 0;
      const down = button('↓', () => moveMedia(index, index + 1)); down.title = t('down'); down.setAttribute('aria-label', t('down')); down.disabled = index === media.length - 1;
      up.textContent = t('up'); down.textContent = t('down');
      actions.append(mediaIcon(up, 'up', true), mediaIcon(down, 'down', true));
    }
    card.append(details, availability, el('span', item.kind === 'clock' ? (language() === 'sk' ? 'Hodiny' : 'Clock') : item.mimeType.split('/').at(-1).toUpperCase(), 'media-format'),
      toggle, actions, dialog);
    return card;
  }

  async function mutateMedia(item, method, data) {
    if (working || uploadInfo) return;
    const nonce = loadId;
    working = true;
    render();
    try {
      const result = await request(`/media/${item.id}`, method, data);
      if (nonce !== loadId) return;
      media = method === 'DELETE' ? media.filter(entry => entry.id !== item.id)
        : media.map(entry => entry.id === item.id ? result : entry);
      notify(t(method === 'DELETE' ? 'deleted' : 'saved'));
    } catch (error) {
      if (nonce === loadId) notify(errorText(error), true);
    } finally {
      if (nonce === loadId) {
        working = false;
        render();
      }
    }
  }

  let draggedMedia;
  async function moveMedia(from, to) {
    if (working || uploadInfo || from < 0 || to < 0 || to >= media.length || from === to) return;
    const ordered = [...media]; ordered.splice(to, 0, ordered.splice(from, 1)[0]);
    const nonce = loadId; working = true; render();
    try {
      const next = await request('/media/order', 'PUT', { revision: program.revision, ids: ordered.map(item => item.id) });
      if (nonce !== loadId) return;
      media = ordered; program = next; notify(t('saved'));
    } catch (error) { if (nonce === loadId) notify(errorText(error), true); }
    finally { if (nonce === loadId) { working = false; render(); } }
  }

  function render() {
    if (!tab) return;
    for (const url of previewUrls) URL.revokeObjectURL(url);
    previewUrls = [];
    const heading = el('h1', t('playbackOverview'));
    const notice = el('p', message, `content-message${messageIsError ? ' error' : ''}`);
    notice.setAttribute('role', 'status');
    const header = el('header', '', 'playback-heading');
    header.append(heading);
    root.replaceChildren(header, notice);
    if (!connected) {
      const link = el('a', t('needToken'), 'nav-link');
      link.href = '#connection';
      root.append(link);
      return;
    }
    if (!media || !program) {
      root.append(working ? el('p', t('loadingContent')) : button(t('reload'), load));
      return;
    }
    const section = el('fieldset', '', 'feature-content');
    section.disabled = working;
    const view = mediaView();
    header.append(playbackButtons({ request, language, onError: text => notify(text, Boolean(text)) }), view.querySelector('.media-upload > button'));
    section.append(view);
    root.append(section);
    if (uploadInfo) paintUpload();
  }

  return {
    show(view, authenticated) {
      const previouslyConnected = connected;
      const changed = tab !== view || connected !== authenticated || shownLanguage !== language();
      connected = authenticated;
      shownLanguage = language();
      tab = view;
      if (!connected && previouslyConnected) {
        ++loadId;
        activeUpload?.abort();
        activeUpload = undefined;
        uploadInfo = undefined;
        uploadFailures = [];
        media = undefined;
        program = undefined;
        working = false;
        message = '';
        for (const url of previewUrls) URL.revokeObjectURL(url);
        previewUrls = [];
        root.replaceChildren();
      }
      if (!tab || !changed) return;
      if (connected && !media && !working) load();
      else render();
    },
  };
}
