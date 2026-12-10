const words = {
  sk: {
    playbackHealth: 'Stav a výkon prehrávania', playbackHelp: 'Živé údaje nášho prehrávača, obnovené každé 2 sekundy. Snímky sú súčty v aktuálnej relácii vrátane prednačítania. Nejde o dôkaz zobrazenia reklám na paneli ani o výkazy QEX.',
    instances: 'Deklarovaný limit súbežných dekodérov', instancesHelp: 'Počet hlási výrobca. Nezaručuje súčasné prehrávanie rovnakého počtu 4K videí.',
    noPlayback: 'Prehrávač zatiaľ neposkytol meranie.', liveUnavailable: 'Živé údaje sa nepodarilo obnoviť. Zobrazené je posledné meranie.',
    state: 'Stav', mode: 'Režim', activity: 'Bežný prehrávač', overlay: 'Prekrytie · viditeľnosť neoverená', format: 'Aktuálne video', decoder: 'Aktívne dekodéry',
    renderedFrames: 'Vykreslené snímky', droppedFrames: 'Zahodené snímky', skippedFrames: 'Preskočené snímky', droppedPercent: 'Podiel zahodených',
    maxConsecutiveDroppedFrames: 'Najviac zahodených za sebou', buffering: 'Čakanie na dáta', recoveries: 'Pokusy o obnovu', stalls: 'Zistené zaseknutia', transitions: 'Dokončené prechody', sampledAt: 'Čas merania',
    playing: 'Prehráva sa', bufferingState: 'Načítava sa', paused: 'Pozastavené obsluhou', suspended: 'Prehrávač nie je aktívny', ready: 'Pripravený / systémová pauza', idle: 'Čaká na obsah', ended: 'Dokončené', clock: 'Hodiny', notice: 'Oznam',
    playback_stalled: 'Zaseknutá časová os videa', playback_recovery: 'Obnova prehrávania', playback_recovery_failed: 'Obnova nepomohla', overlay_started: 'Spustené prekrytie', overlay_stopped: 'Vypnuté prekrytie',

    network: 'Sieť', codecs: 'Video dekodéry', storage: 'Úložisko médií', logs: 'Prevádzkové logy', refresh: 'Obnoviť diagnostiku',
    connection: 'Predvolená sieť', connected: 'Pripojená', disconnected: 'Nie je dostupná', interface: 'Rozhranie', addresses: 'IP adresy',
    dns: 'DNS servery', gateways: 'Predvolená brána', internet: 'Internet overený Androidom', metered: 'Účtované pripojenie',
    networkHelp: 'Údaje hlási Android. Lokálne prehrávanie a administrácia nepotrebujú internet. Diagnostika nevykonáva skenovanie siete.',
    codecHelp: 'Možnosti deklarované zariadením. Plynulé 4K prehrávanie konkrétneho videa musí potvrdiť skúška na obrazovke.',
    hardware: 'Hardvérový', software: 'Softvérový', unknown: 'Nezistené', yes: 'Áno', no: 'Nie', unavailable: 'Údaje nie sú dostupné.',
    noCodecs: 'Android nehlási dostupný H.264 ani H.265 dekodér.', files: 'Súbory', used: 'Použité / limit', free: 'Voľné miesto', reserve: 'Rezerva pre systém a QEX',
    temporary: 'Nedokončené uploady', clean: 'Odstrániť nedokončené uploady', cleanConfirm: 'Odstrániť iba dočasné súbory nedokončeného nahrávania? Uložené médiá a konfigurácia zostanú zachované.',
    cleaned: 'Odstránené súbory', cleanFailed: 'Niektoré dočasné súbory sa nepodarilo odstrániť.', lowSpace: 'Voľné miesto kleslo pod nastavenú rezervu.',
    all: 'Všetky udalosti', errors: 'Chyby a upozornenia', search: 'Hľadať v logoch', empty: 'Žiadne zodpovedajúce udalosti.',
    logHelp: 'Najnovších 250 udalostí. Úplný dostupný záznam je v exporte diagnostiky. Logy sa automaticky rotujú.',
    at: 'Čas', event: 'Udalosť', code: 'Detail', captive: 'Sieť vyžaduje prihlásenie v prehliadači.',
    app_started: 'Spustenie aplikácie', server_started: 'Spustenie servera', server_stopped: 'Zastavenie servera', server_error: 'Chyba servera',
    playback_error: 'Chyba prehrávania', upload_cleanup: 'Vyčistené nedokončené uploady', upload_cleanup_deferred: 'Čistenie odložené',
    configuration_restored: 'Obnovená konfigurácia', configuration_recovered: 'Dokončená prerušená obnova',
    update_checked: 'Skontrolované aktualizácie', update_verified: 'Overené APK', update_submitted: 'Odovzdané systémovej inštalácii',
    update_installed: 'Aktualizácia nainštalovaná', update_install_failed: 'Inštalácia zlyhala', update_error: 'Chyba aktualizácie', display_power: 'Ovládanie napájania',
  },
  en: {
    playbackHealth: 'Playback health and performance', playbackHelp: 'Live diagnostics from our player, refreshed every 2 seconds. Frame counts cover this session, including preloading. They are not proof of display or QEX advertising reports.',
    instances: 'Reported concurrent decoder limit', instancesHelp: 'Reported by the manufacturer. Does not guarantee the same number of simultaneous 4K streams.',
    noPlayback: 'No playback measurements yet.', liveUnavailable: 'Live refresh failed. Showing the last available sample.',
    state: 'State', mode: 'Mode', activity: 'Standard player', overlay: 'Overlay · visibility unverified', format: 'Current video', decoder: 'Active decoders',
    renderedFrames: 'Rendered frames', droppedFrames: 'Dropped frames', skippedFrames: 'Skipped frames', droppedPercent: 'Dropped percentage',
    maxConsecutiveDroppedFrames: 'Maximum consecutive drops', buffering: 'Buffering time', recoveries: 'Recovery attempts', stalls: 'Detected stalls', transitions: 'Completed transitions', sampledAt: 'Sample time',
    playing: 'Playing', bufferingState: 'Buffering', paused: 'Paused by operator', suspended: 'Player inactive', ready: 'Ready / system pause', idle: 'Waiting for content', ended: 'Ended', clock: 'Clock', notice: 'Announcement',
    playback_stalled: 'Video timeline stalled', playback_recovery: 'Playback recovery', playback_recovery_failed: 'Recovery failed', overlay_started: 'Overlay started', overlay_stopped: 'Overlay stopped',

    network: 'Network', codecs: 'Video decoders', storage: 'Media storage', logs: 'Operational logs', refresh: 'Refresh diagnostics',
    connection: 'Default network', connected: 'Connected', disconnected: 'Unavailable', interface: 'Interface', addresses: 'IP addresses',
    dns: 'DNS servers', gateways: 'Default gateway', internet: 'Internet validated by Android', metered: 'Metered connection',
    networkHelp: 'Reported by Android. Local playback and administration do not require internet. Diagnostics does not scan the network.',
    codecHelp: 'Capabilities reported by the device. Smooth 4K playback of a particular video must be verified on the display.',
    hardware: 'Hardware', software: 'Software', unknown: 'Unknown', yes: 'Yes', no: 'No', unavailable: 'Data is unavailable.',
    noCodecs: 'Android reports no available H.264 or H.265 decoder.', files: 'Files', used: 'Used / limit', free: 'Free space', reserve: 'System and QEX reserve',
    temporary: 'Incomplete uploads', clean: 'Remove incomplete uploads', cleanConfirm: 'Remove only temporary files from incomplete uploads? Saved media and configuration will be preserved.',
    cleaned: 'Files removed', cleanFailed: 'Some temporary files could not be removed.', lowSpace: 'Free space is below the configured reserve.',
    all: 'All events', errors: 'Errors and warnings', search: 'Search logs', empty: 'No matching events.',
    logHelp: 'Latest 250 events. Export diagnostics for all retained events. Logs rotate automatically.',
    at: 'Time', event: 'Event', code: 'Detail', captive: 'This network requires browser sign-in.',
    app_started: 'Application started', server_started: 'Server started', server_stopped: 'Server stopped', server_error: 'Server error',
    playback_error: 'Playback error', upload_cleanup: 'Incomplete uploads removed', upload_cleanup_deferred: 'Cleanup deferred',
    configuration_restored: 'Configuration restored', configuration_recovered: 'Interrupted restore completed',
    update_checked: 'Updates checked', update_verified: 'APK verified', update_submitted: 'Submitted to system installer',
    update_installed: 'Update installed', update_install_failed: 'Installation failed', update_error: 'Update error', display_power: 'Display power control',
  },
};
const n = (tag, text = '', className = '') => {
  const node = document.createElement(tag); node.textContent = text; node.className = className; return node;
};
export function deviceDiagnostics(root, { request, language, perform, confirmAction }) {
  const t = key => words[language()][key] || key;
  const wrapper = n('div', '', 'content-stack device-diagnostics'); root.append(wrapper);
  const section = key => { const node = n('section', '', 'panel content-stack'); node.append(n('h2', t(key))); wrapper.append(node); return node; };
  const playback = section('playbackHealth');
  const playbackRows = n('dl', '', 'metrics playback-health-metrics'), liveStatus = n('p');
  playback.append(n('p', t('playbackHelp')), playbackRows, liveStatus);
  let loading = false, polling = false;
  const network = section('network'), codecs = section('codecs'), storage = section('storage'), logs = section('logs');
  const networkRows = n('dl', '', 'metrics'); network.append(n('p', t('networkHelp')), networkRows);
  const codecRows = n('div', '', 'decoder-list'); codecs.append(n('p', t('codecHelp')), codecRows, n('p', t('instancesHelp')));
  const storageRows = n('dl', '', 'metrics'), storageNotice = n('p'); storageNotice.setAttribute('role', 'status');
  const clean = n('button', t('clean'), 'secondary'); clean.type = 'button'; storage.append(storageRows, clean, storageNotice);
  const actions = n('div', '', 'diagnostic-filters');
  const searchLabel = n('label', t('search'), 'field'), search = n('input'); search.type = 'search'; search.maxLength = 100; searchLabel.append(search);
  const filterLabel = n('label', t('event'), 'field'), filter = n('select');
  for (const key of ['all', 'errors']) { const option = n('option', t(key)); option.value = key; filter.append(option); }
  filterLabel.append(filter); actions.append(searchLabel, filterLabel);
  const logRows = n('ol', '', 'diagnostic-events'); logs.append(n('p', t('logHelp')), actions, logRows);
  let events = [];
  const size = value => new Intl.NumberFormat(language(), { maximumFractionDigits: 2 }).format(value / 1024 ** 2) + ' MiB';
  const boolean = value => value == null ? t('unknown') : t(value ? 'yes' : 'no');
  function metric(parent, key, value) { const row = n('div'); row.append(n('dt', t(key)), n('dd', value)); parent.append(row); }
  function drawLogs() {
    logRows.replaceChildren();
    const query = search.value.toLocaleLowerCase();
    for (const item of events) {
      const error = /error|failed|deferred|stalled/.test(item.event);
      if (filter.value === 'errors' && !error) continue;
      if (![item.event, item.code, t(item.event)].join(' ').toLocaleLowerCase().includes(query)) continue;
      const row = n('li', '', 'diagnostic-event' + (error ? ' diagnostic-event-error' : ''));
      const when = n('time', new Date(item.at).toLocaleString(language() === 'sk' ? 'sk-SK' : 'en-GB'));
      when.dateTime = new Date(item.at).toISOString();
      row.append(when, n('strong', t(item.event)), n('code', item.code || '—')); logRows.append(row);
    }
    if (!logRows.children.length) logRows.append(n('li', t('empty'), 'muted'));
  }
  search.oninput = filter.onchange = drawLogs;
  function drawPlayback(data) {
    playbackRows.replaceChildren(); liveStatus.textContent = '';
    if (!data.available) { metric(playbackRows, 'state', t('noPlayback')); return; }
    metric(playbackRows, 'state', t(data.state === 'buffering' ? 'bufferingState' : data.state));
    metric(playbackRows, 'mode', t(data.mode));
    const format = data.videoFormat;
    metric(playbackRows, 'format', format ? `${format.width} × ${format.height} · ${format.mime}${format.frameRate ? ' · ' + format.frameRate + ' fps' : ''}` : '—');
    metric(playbackRows, 'decoder', data.decoders.map(d => `${d.name} × ${d.instances}`).join(', ') || '—');
    for (const key of ['renderedFrames', 'droppedFrames', 'skippedFrames', 'maxConsecutiveDroppedFrames', 'stalls', 'recoveries', 'transitions'])
      metric(playbackRows, key, new Intl.NumberFormat(language()).format(data[key]));
    metric(playbackRows, 'droppedPercent', data.droppedPercent == null ? '—' : data.droppedPercent.toFixed(2) + ' %');
    metric(playbackRows, 'buffering', (data.bufferingMs / 1000).toFixed(1) + ' s');
    metric(playbackRows, 'sampledAt', new Date(data.sampledAt).toLocaleString(language() === 'sk' ? 'sk-SK' : 'en-GB'));
  }
  async function pollPlayback() {
    if (!wrapper.isConnected) return;
    if (loading || document.visibilityState !== 'visible' || !wrapper.getClientRects().length) {
      setTimeout(pollPlayback, 2000); return;
    }
    loading = true;
    try {
      const data = await request('/maintenance/diagnostics/playback');
      if (wrapper.isConnected) drawPlayback(data);
    } catch { if (wrapper.isConnected) liveStatus.textContent = t('liveUnavailable'); }
    finally { loading = false; if (wrapper.isConnected) setTimeout(pollPlayback, 2000); }
  }
  async function load() {
    if (loading) return;
    loading = true;
    try {
      const data = await request('/maintenance/diagnostics/details');
      const recent = await request('/maintenance/diagnostics/logs');
      if (!wrapper.isConnected) return;
      networkRows.replaceChildren(); codecRows.replaceChildren(); storageRows.replaceChildren();
      drawPlayback(data.playback || {});
      const net = data.network;
      if (!net.available) metric(networkRows, 'connection', t('unavailable'));
      else {
        metric(networkRows, 'connection', t(net.connected ? 'connected' : 'disconnected'));
        metric(networkRows, 'interface', [net.interface, ...(net.transports || []).map(x => ({wifi: 'Wi-Fi', ethernet: 'Ethernet', vpn: 'VPN', cellular: 'Mobile'})[x] || x)].filter(Boolean).join(' · ') || '—');
        for (const key of ['addresses', 'dns', 'gateways']) metric(networkRows, key, net[key].join(', ') || '—');
        metric(networkRows, 'internet', boolean(net.validated)); metric(networkRows, 'metered', boolean(net.metered));
        if (net.captivePortal) networkRows.append(n('p', t('captive'), 'error'));
      }
      if (!data.decoders.available) codecRows.append(n('p', t('unavailable')));
      else if (!data.decoders.items.length) codecRows.append(n('p', t('noCodecs')));
      for (const codec of data.decoders.items) {
        const row = n('article', '', 'decoder-card');
        row.append(n('h3', codec.mime === 'video/avc' ? 'H.264 / AVC' : 'H.265 / HEVC'), n('code', codec.name));
        row.append(n('p', codec.hardwareAccelerated == null ? t('unknown') : t(codec.hardwareAccelerated ? 'hardware' : 'software')));
        const modes = n('dl');
        if (codec.error) row.append(n('p', t('unavailable')));
        else for (const [key, label] of [['fullHd60', '1080p · 60 fps'], ['uhd30', '4K · 30 fps'], ['uhd60', '4K · 60 fps']]) metric(modes, label, boolean(codec[key]));
        metric(modes, 'instances', codec.maxSupportedInstances == null ? t('unknown') : String(codec.maxSupportedInstances));
        row.append(modes); codecRows.append(row);
      }
      const store = data.storage;
      metric(storageRows, 'files', String(store.mediaCount)); metric(storageRows, 'used', size(store.mediaBytes) + ' / ' + size(store.limitBytes));
      metric(storageRows, 'free', size(store.freeBytes)); metric(storageRows, 'reserve', size(store.reserveBytes));
      metric(storageRows, 'temporary', store.temporaryCount + ' · ' + size(store.temporaryBytes));
      if (store.freeBytes < store.reserveBytes) storageRows.append(n('p', t('lowSpace'), 'error'));
      events = recent.events; drawLogs();
    } finally {
      loading = false;
      if (!polling && wrapper.isConnected) { polling = true; setTimeout(pollPlayback, 2000); }
    }
  }
  clean.onclick = () => perform(async () => {
    if (!await confirmAction(t('cleanConfirm'))) return;
    const result = await request('/maintenance/storage/cleanup', 'POST');
    if (!wrapper.isConnected) return;
    storageNotice.textContent = `${t('cleaned')}: ${result.removedFiles} · ${size(result.freedBytes)}`;
    if (result.failedFiles) storageNotice.textContent += ' · ' + t('cleanFailed');
    await load();
  });
  const refresh = n('button', t('refresh'), 'secondary'); refresh.type = 'button'; refresh.onclick = () => perform(load); wrapper.prepend(refresh);
  return load;
}
