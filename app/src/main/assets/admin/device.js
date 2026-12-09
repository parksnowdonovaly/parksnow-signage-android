const words = {
  sk: { overlay: 'Prekrytie · viditeľnosť na paneli neoverená', clockEnabled: 'Zaraďovať hodiny medzi médiá', clockSeconds: 'Dĺžka hodín (sekundy)', clockEvery: 'Hodiny po počte médií', settings: 'Zariadenie a prehrávanie', name: 'Názov zariadenia', port: 'Port HTTPS', boot: 'Spustiť po zapnutí Androidu', muted: 'Vypnúť zvuk médií', imageSeconds: 'Predvolená dĺžka obrázkov (sekundy)', mediaLimitMiB: 'Limit médií (MiB)', reserveMiB: 'Rezerva pre Android a QEX (MiB)', save: 'Uložiť nastavenia', saved: 'Nastavenia uložené.', restart: 'Nový port sa použije po opätovnom spustení servera. Aktuálne pripojenie zostáva dostupné.', used: 'Médiá', free: 'Voľné miesto', previous: 'Predchádzajúca', next: 'Nasledujúca', pause: 'Pozastaviť', resume: 'Pokračovať', player_not_available: 'Prehrávač ani prekrytie nie sú aktívne alebo sa práve zobrazuje oznam.', invalid_settings: 'Skontrolujte názov, port a povolené rozsahy.', limit_below_usage: 'Limit nemôže byť menší než veľkosť uložených médií.', failed: 'Operácia sa nepodarila. Skúste znova.', current: 'Aktuálny obsah', resolution: 'Rozlíšenie', memory: 'Voľná RAM / spolu', storage: 'Voľné úložisko / spolu', addresses: 'IP adresy', inactive: 'Prehrávač nie je v popredí', clock: 'Hodiny', notice: 'Oznam', idle: 'Nehrá sa', error: 'Chyba prehrávania', timeZone: 'Časové pásmo', limitHelp: '1 GiB = 1024 MiB. Už uložené médiá sa pri znížení limitu automaticky nemažú.' },
  en: { overlay: 'Overlay · panel visibility unverified', clockEnabled: 'Show clock between media', clockSeconds: 'Clock duration (seconds)', clockEvery: 'Show clock after media items', settings: 'Device and playback', name: 'Device name', port: 'HTTPS port', boot: 'Start after Android boot', muted: 'Mute media audio', imageSeconds: 'Default image duration (seconds)', mediaLimitMiB: 'Media limit (MiB)', reserveMiB: 'Reserve for Android and QEX (MiB)', save: 'Save settings', saved: 'Settings saved.', restart: 'The new port applies after restarting the server. Your current connection remains available.', used: 'Media', free: 'Free space', previous: 'Previous', next: 'Next', pause: 'Pause', resume: 'Resume', player_not_available: 'Neither player nor overlay is active, or an announcement is being shown.', invalid_settings: 'Check the name, port and allowed ranges.', limit_below_usage: 'The limit cannot be smaller than stored media.', failed: 'The operation failed. Try again.', current: 'Current content', resolution: 'Resolution', memory: 'Free RAM / total', storage: 'Free storage / total', addresses: 'IP addresses', inactive: 'Player is not in the foreground', clock: 'Clock', notice: 'Announcement', idle: 'Not playing', error: 'Playback error', timeZone: 'Time zone', limitHelp: '1 GiB = 1024 MiB. Lowering the limit never automatically deletes existing media.' },
};
const node = (tag, text = '', cls = '') => { const n = document.createElement(tag); n.textContent = text; n.className = cls; return n; };
const bytes = value => `${(value / 1024 ** 3).toFixed(2)} GiB`;
export function playbackButtons({ request, language, onError = () => {} }) {
  const box = node('div', '', 'actions playback-controls');
  const icons = { previous: 'M4 5v14M19 5 7 12l12 7z', next: 'M20 5v14M5 5l12 7-12 7z', pause: 'M8 5v14M16 5v14', resume: 'M7 4v16l13-8z' };
  for (const command of ['previous', 'next', 'pause', 'resume']) {
    const b = node('button', '', 'secondary'); b.type = 'button';
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    for (const [key, value] of Object.entries({ viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', 'stroke-width': '2', 'stroke-linecap': 'round', 'stroke-linejoin': 'round', 'aria-hidden': 'true', class: 'ui-icon' })) svg.setAttribute(key, value);
    const path = document.createElementNS(svg.namespaceURI, 'path'); path.setAttribute('d', icons[command]); svg.append(path);
    b.append(svg, node('span', words[language()][command]));
    b.onclick = async () => {
      box.querySelectorAll('button').forEach(button => button.disabled = true);
      try { await request('/player', 'POST', { command }); onError(''); }
      catch (error) { onError(words[language()][error.message] || words[language()].failed); }
      finally { box.querySelectorAll('button').forEach(button => button.disabled = false); }
    };
    box.append(b);
  }
  return box;
}
export function deviceMetrics(root, data, language) {
  root.replaceChildren(); if (!data) return;
  const t = words[language], p = data.player || {};
  const current = p.presentationMode === 'overlay' ? `${t.overlay} · ${data.currentMediaTitle || t[p.kind] || '—'}` : !p.visible ? t.inactive : p.kind === 'media' ? (data.currentMediaTitle || p.mediaId || '—') : (t[p.kind] || '—');
  const rows = { name: data.deviceName, current, resolution: data.resolution, timeZone: data.timeZone,
    addresses: (data.addresses || []).join(', '), memory: `${bytes(data.ramFreeBytes)} / ${bytes(data.ramTotalBytes)}`, storage: `${bytes(data.storageFreeBytes)} / ${bytes(data.storageTotalBytes)}` };
  for (const [key, value] of Object.entries(rows)) { const row = node('div'); row.append(node('dt', t[key]), node('dd', value || '—')); root.append(row); }
}
export function mountDeviceSettings(root, { request, language }) {
  let visible = false, locale = '', epoch = 0;
  return { show(open) {
    if (open === visible && locale === language()) return;
    visible = open; locale = language(); const generation = ++epoch;
    root.replaceChildren(); if (!open) return;
    const t = words[locale];
    const message = node('p', '', 'content-message'); message.setAttribute('role', 'status');
    const panel = node('form', '', 'panel content-stack'); panel.append(node('h2', t.settings), message); root.append(panel);
    request('/settings').then(data => {
      if (epoch !== generation) return;
      const inputs = {}, fields = node('div', '', 'fields');
      const bounds = { clockSeconds: [5, 300], clockEvery: [1, 100], port: [1024, 65535], imageSeconds: [1, 300], mediaLimitMiB: [256, 262144], reserveMiB: [512, 65536] };
      for (const key of ['name', 'port', 'imageSeconds', 'mediaLimitMiB', 'reserveMiB', 'boot', 'muted']) {
        const label = node('label', t[key], 'field'); const input = node('input'); inputs[key] = input;
        input.type = ['boot', 'muted', 'clockEnabled'].includes(key) ? 'checkbox' : bounds[key] ? 'number' : 'text';
        if (input.type === 'checkbox') input.checked = data[key];
        else { input.value = data[key]; input.required = true; }
        if (bounds[key]) { input.min = bounds[key][0]; input.max = bounds[key][1]; input.step = 1; }
        if (key === 'name') input.maxLength = 80;
        label.append(input); fields.append(label);
      }
      const save = node('button', t.save); save.type = 'submit';
      panel.append(fields, node('p', `${t.used}: ${bytes(data.mediaUsedBytes)} · ${t.free}: ${bytes(data.freeBytes)}`), node('p', t.limitHelp), save);
      panel.onsubmit = async event => {
        event.preventDefault(); save.disabled = true; message.textContent = '';
        const body = Object.fromEntries(Object.entries(inputs).map(([key, input]) => [key, input.type === 'checkbox' ? input.checked : input.type === 'number' ? Number(input.value) : input.value]));
        try {
          const result = await request('/settings', 'PUT', body);
          if (epoch === generation) message.textContent = t.saved + (result.restartForPort ? ' ' + t.restart : '');
        } catch (error) { if (epoch === generation) message.textContent = t[error.message] || t.failed; }
        finally { save.disabled = false; }
      };
    }).catch(() => { if (epoch === generation) message.textContent = t.failed; });
  } };
}
