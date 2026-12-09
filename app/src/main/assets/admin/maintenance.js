import { deviceDiagnostics } from '/assets/diagnostics.js';
const labels = {
  sk: {
    done: 'Hotovo.', version: 'Verzia aplikácie', deviceTime: 'Čas zariadenia', timezone: 'Časové pásmo',
    updates: 'Aktualizácie', backup: 'Záloha a obnova', diagnostics: 'Diagnostika',
    repository: 'GitHub repozitár (vlastník/názov)', channel: 'Kanál', save: 'Uložiť', check: 'Skontrolovať aktualizácie',
    download: 'Stiahnuť APK', install: 'Pripraviť inštaláciu', current: 'Nainštalovaná verzia', available: 'Dostupná verzia',
    changelog: 'Zmeny vo verzii', password: 'Heslo zálohy (aspoň 12 znakov)', export: 'Stiahnuť šifrovanú zálohu',
    recovery: 'Stiahnuť zálohu pred poslednou zmenou', restore: 'Obnoviť konfiguráciu', file: 'Súbor zálohy',
    backupHelp: 'Záloha obsahuje účty, plán prehrávania, oznamy a nastavenia. Videá a obrázky zostávajú v zariadení. Na obnovenie potrebujete heslo zálohy.',
    restoreConfirm: 'Nahradiť konfiguráciu a účty obsahom zálohy? Aktuálna konfigurácia sa najprv zálohuje. Potom sa budete musieť znova prihlásiť.',
    restored: 'Konfigurácia bola obnovená. Prihláste sa účtom zo zálohy. Zmenený port a nastavenia spúšťania sa použijú po opätovnom spustení aplikácie.',
    installHelp: 'Na TV otvorte Nastavenia → Aktualizácie → Otvoriť inštaláciu alebo notifikáciu ParkSnow. Android si vyžiada potvrdenie.',
    installConfirm: 'Pripraviť aktualizáciu na potvrdenie na TV? Po potvrdení Android pri výmene APK ukončí aktuálne prehrávanie.',
    refresh: 'Obnoviť', exportDiagnostics: 'Exportovať diagnostiku', loading: 'Pracujem…', saved: 'Uložené.',
    upload_busy: 'Prebieha nahrávanie. Čistenie skúste po jeho dokončení.',
    failed: 'Operácia sa nepodarila. Skontrolujte spojenie a zadané údaje.',
    idle: 'Zdroj aktualizácií ešte nebol skontrolovaný.', checking: 'Kontrolujem GitHub Releases…', up_to_date: 'Nie je dostupná novšia vhodná verzia.',
    downloading: 'Sťahujem APK', verifying: 'Overujem podpis a integritu APK…', ready: 'APK je overené a pripravené.',
    awaiting_local: 'Čaká sa na potvrdenie na TV.', awaiting_confirmation: 'Potvrďte systémové okno Androidu.', installing: 'Prebieha inštalácia.',
    installed: 'Aktualizácia bola nainštalovaná.', interrupted: 'Sťahovanie bolo prerušené. Skontrolujte aktualizácie znova.', error: 'Aktualizácia zlyhala.',
    installer_status_3: 'Inštalácia bola zrušená alebo odmietnutá. Účty a médiá zostali zachované.',
    installer_status_2: 'Android zablokoval inštaláciu. Skontrolujte upozornenie na TV.',
    repository_required: 'Najprv nastavte GitHub repozitár.', update_busy: 'Prebieha iná aktualizačná operácia.',
    release_missing_digest: 'Vydanie nemá platný SHA-256 odtlačok APK.', apk_wrong_signer: 'APK je podpísané iným kľúčom.',
    apk_integrity: 'APK neprešlo kontrolou integrity.', apk_signature_invalid: 'Podpis APK nie je platný.', apk_wrong_package: 'APK patrí inej aplikácii.',
    apk_version: 'APK nemá očakávanú novšiu verziu.', update_storage: 'Na aktualizáciu nie je dostatok voľného miesta.',
    backup_password_or_damage: 'Nesprávne heslo alebo poškodená záloha.', invalid_backup_or_settings: 'Neplatné nastavenia alebo záloha. Všetky médiá zo zálohy musia byť prítomné v zariadení.',
    model: 'Zariadenie', android: 'Android', ram: 'Voľná RAM / spolu', storage: 'Voľné úložisko / spolu', heap: 'Pamäť aplikácie (PSS)',
    resolution: 'Rozlíšenie', addresses: 'IP adresy', playback: 'Prehrávač v popredí', yes: 'Áno', no: 'Nie',
    playbackError: 'Posledná chyba prehrávania', none: 'Žiadna zaznamenaná', uptime: 'Doba behu zariadenia',
    diagnosticsHelp: 'Export obsahuje technický stav a obmedzené prevádzkové logy. Stav zobrazovania QEX zatiaľ nevieme spoľahlivo merať.',
  },
  en: {
    done: 'Done.', version: 'App version', deviceTime: 'Device time', timezone: 'Time zone',
    updates: 'Updates', backup: 'Backup and restore', diagnostics: 'Diagnostics',
    repository: 'GitHub repository (owner/name)', channel: 'Channel', save: 'Save', check: 'Check for updates',
    download: 'Download APK', install: 'Prepare installation', current: 'Installed version', available: 'Available version',
    changelog: 'Changelog', password: 'Backup password (at least 12 characters)', export: 'Download encrypted backup',
    recovery: 'Download backup before last change', restore: 'Restore configuration', file: 'Backup file',
    backupHelp: 'Includes accounts, playback plan, announcements and settings. Videos and images stay on the device. Restore requires the backup password.',
    restoreConfirm: 'Replace configuration and accounts with this backup? Current configuration will be backed up first. You will need to sign in again.',
    restored: 'Configuration restored. Sign in with an account from the backup. Changed port and startup settings apply after restarting the app.',
    installHelp: 'On the TV open Settings → Updates → Open installer, or the ParkSnow notification. Android will request confirmation.',
    installConfirm: 'Prepare this update for confirmation on the TV? Once confirmed, Android will close playback while replacing the APK.',
    refresh: 'Refresh', exportDiagnostics: 'Export diagnostics', loading: 'Working…', saved: 'Saved.',
    upload_busy: 'An upload is in progress. Try cleanup after it finishes.',
    failed: 'The operation failed. Check your connection and input.',
    idle: 'Update source has not been checked.', checking: 'Checking GitHub Releases…', up_to_date: 'No newer compatible release is available.',
    downloading: 'Downloading APK', verifying: 'Verifying APK signature and integrity…', ready: 'APK verified and ready.',
    awaiting_local: 'Waiting for confirmation on the TV.', awaiting_confirmation: 'Confirm the Android system dialog.', installing: 'Installing.',
    installed: 'Update installed.', interrupted: 'Download interrupted. Check for updates again.', error: 'Update failed.',
    installer_status_3: 'Installation was cancelled or declined. Accounts and media were preserved.',
    installer_status_2: 'Android blocked installation. Check the notice on the TV.',
    repository_required: 'Configure a GitHub repository first.', update_busy: 'Another update operation is running.',
    release_missing_digest: 'Release is missing a valid APK SHA-256 digest.', apk_wrong_signer: 'APK is signed with a different key.',
    apk_integrity: 'APK integrity check failed.', apk_signature_invalid: 'APK signature is invalid.', apk_wrong_package: 'APK belongs to another app.',
    apk_version: 'APK does not contain the expected newer version.', update_storage: 'Not enough free storage for the update.',
    backup_password_or_damage: 'Wrong password or damaged backup.', invalid_backup_or_settings: 'Invalid settings or backup. All referenced media must be present on the device.',
    model: 'Device', android: 'Android', ram: 'Free RAM / total', storage: 'Free storage / total', heap: 'App memory (PSS)',
    resolution: 'Resolution', addresses: 'IP addresses', playback: 'Player in foreground', yes: 'Yes', no: 'No',
    playbackError: 'Last playback error', none: 'None recorded', uptime: 'Device uptime',
    diagnosticsHelp: 'Export includes technical state and bounded operational logs. QEX visibility cannot yet be reliably measured.',
  },
};
export const maintenanceText = (lang, key) => labels[lang][key];
const node = (tag, text = '', className = '') => {
  const result = document.createElement(tag); result.textContent = text; result.className = className; return result;
};
export function mountMaintenance(root, { request, language, onRestored }) {
  let view = '', locale = '', generation = 0, timer, busy = false, message, statusPanel, state;
  const t = key => maintenanceText(language(), key) || key;
  const path = suffix => '/maintenance/' + suffix;
  function button(key, action) {
    const result = node('button', t(key), 'secondary'); result.type = 'button'; result.addEventListener('click', () => perform(action)); return result;
  }
  function field(key, type = 'text') {
    const label = node('label', t(key), 'field'); const input = node('input'); input.type = type; label.append(input); return [label, input];
  }
  function panel(title) { const result = node('section', '', 'panel content-stack'); result.append(node('h2', t(title))); root.append(result); return result; }
  async function perform(action) {
    if (busy) return;
    busy = true; const epoch = generation;
    message.textContent = t('loading'); message.className = 'content-message';
    root.querySelectorAll('button').forEach(b => b.disabled = true);
    try { await action(); if (epoch === generation) message.textContent = t('done'); }
    catch (error) { if (epoch === generation) { message.textContent = labels[language()][error.message] || t('failed'); message.className = 'error'; } }
    finally { if (epoch === generation) { busy = false; root.querySelectorAll('button').forEach(b => b.disabled = false); if (view === 'updates') showUpdateState(); } }
  }
  function download(data, name) {
    const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }));
    const link = node('a'); link.href = url; link.download = name; link.click(); setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  function showUpdateState() {
    if (!statusPanel || !state) return;
    statusPanel.replaceChildren(node('h2', t('current') + ' · ' + state.currentVersion));
    statusPanel.append(node('p', t(state.phase) + (state.phase === 'downloading' ? ` · ${state.progress || 0}%` : '')));
    if (state.error) statusPanel.append(node('p', labels[language()][state.error] || `${t('failed')} (${state.error})`, 'error'));
    const release = state.release;
    if (release) {
      statusPanel.append(node('h3', `${t('available')} · ${release.name}`));
      const actions = node('div', '', 'actions');
      const get = button('download', async () => { await request(path('updates/download'), 'POST'); await loadUpdate(); });
      get.disabled = busy || state.busy || !['available', 'error', 'interrupted'].includes(state.phase);
      const install = button('install', async () => {
        if (!await confirmAction(t('installConfirm'))) return;
        await request(path('updates/install'), 'POST'); await loadUpdate();
      });
      install.disabled = busy || state.busy || !['ready', 'awaiting_local'].includes(state.phase);
      actions.append(get, install); statusPanel.append(actions);
      if (['ready', 'awaiting_local', 'awaiting_confirmation'].includes(state.phase)) statusPanel.append(node('p', t('installHelp')));
      statusPanel.append(node('h3', t('changelog')), node('pre', release.notes, 'maintenance-notes'));
    }
  }
  async function loadUpdate() {
    const epoch = generation; const value = await request(path('updates'));
    if (epoch !== generation) return;
    state = value; showUpdateState();
  }
  function confirmAction(text) {
    return new Promise(resolve => {
      const dialog = node('dialog', '', 'panel content-stack'); dialog.append(node('p', text));
      const cancel = node('button', language() === 'sk' ? 'Zrušiť' : 'Cancel', 'secondary');
      const confirm = node('button', language() === 'sk' ? 'Potvrdiť' : 'Confirm');
      const close = answer => { dialog.close(); dialog.remove(); resolve(answer); };
      cancel.onclick = () => close(false); confirm.onclick = () => close(true);
      dialog.oncancel = event => { event.preventDefault(); close(false); };
      dialog.append(cancel, confirm); root.append(dialog); dialog.showModal(); cancel.focus();
    });
  }
  function render() {
    root.replaceChildren(node('h1', t(view)));
    message = node('p', '', 'content-message'); message.setAttribute('role', 'status'); root.append(message);
    if (view === 'updates') {
      const settings = panel('updates');
      const [repoLabel, repository] = field('repository'); repository.value = state?.repository || ''; repository.maxLength = 201;
      const channelLabel = node('label', t('channel'), 'field'); const channel = node('select');
      for (const value of ['stable', 'beta']) { const option = node('option', value === 'stable' ? 'Stable' : 'Beta'); option.value = value; channel.append(option); }
      channel.value = state?.channel || 'stable'; channelLabel.append(channel);
      settings.append(repoLabel, channelLabel, button('save', async () => {
        await request(path('updates/config'), 'PUT', { repository: repository.value.trim(), channel: channel.value }); await loadUpdate();
      }), button('check', async () => { await request(path('updates/check'), 'POST'); await loadUpdate(); }));
      statusPanel = panel('current'); showUpdateState();
    } else if (view === 'backup') {
      const settings = panel('backup'); settings.append(node('p', t('backupHelp')));
      const [passwordLabel, password] = field('password', 'password'); password.minLength = 12; password.maxLength = 128; password.autocomplete = 'new-password';
      settings.append(passwordLabel);
      function secret() { if (password.value.length < 12 || password.value.length > 128) throw new Error('invalid_backup_or_settings'); return password.value; }
      settings.append(button('export', async () => { const data = await request(path('backup'), 'POST', { password: secret() }); download(data, 'parksnow-backup.json'); password.value = ''; }),
        button('recovery', async () => { const data = await request(path('backup'), 'POST', { password: secret(), recovery: true }); download(data, 'parksnow-recovery.json'); password.value = ''; }));
      const [fileLabel, file] = field('file', 'file'); file.accept = '.json,application/json'; settings.append(fileLabel);
      settings.append(button('restore', async () => {
        const selected = file.files[0]; const value = secret();
        if (!selected || selected.size > 4 * 1024 * 1024) throw new Error('invalid_backup_or_settings');
        const backup = JSON.parse(await selected.text());
        if (!await confirmAction(t('restoreConfirm'))) return;
        await request(path('restore'), 'POST', { password: value, backup });
        password.value = ''; file.value = ''; onRestored(t('restored'));
      }));
    } else {
      const info = panel('diagnostics'); info.append(node('p', t('diagnosticsHelp')));
      const metrics = node('dl', '', 'metrics'); info.append(metrics);
      const bytes = value => `${(value / 1024 ** 3).toFixed(2)} GB`;
      async function load() {
        const epoch = generation; const data = await request(path('diagnostics')); if (epoch !== generation) return;
        metrics.replaceChildren();
        const rows = { model: data.model, version: data.version,
          deviceTime: new Date(data.generatedAt).toLocaleString(language() === 'sk' ? 'sk-SK' : 'en-GB', { timeZone: data.timeZone }), timezone: data.timeZone, android: `${data.android} (SDK ${data.sdk})`,
          ram: `${bytes(data.ramFreeBytes)} / ${bytes(data.ramTotalBytes)}`, storage: `${bytes(data.storageFreeBytes)} / ${bytes(data.storageTotalBytes)}`,
          heap: `${Math.round(data.appPssBytes / 1024 ** 2)} MB`, resolution: data.resolution, addresses: data.addresses.join(', '),
          playback: t(data.playbackVisible ? 'yes' : 'no'), playbackError: data.lastPlaybackError || t('none'), uptime: `${Math.floor(data.deviceUptimeSeconds / 3600)} h ${Math.floor(data.deviceUptimeSeconds / 60) % 60} min` };
        for (const [key, value] of Object.entries(rows)) { const row = node('div'); row.append(node('dt', t(key)), node('dd', value)); metrics.append(row); }
      }
      info.append(button('refresh', load), button('exportDiagnostics', async () => download(await request(path('diagnostics/export')), 'parksnow-diagnostics.json')));
      const loadDetails = deviceDiagnostics(root, { request, language, perform, confirmAction });
      perform(async () => { await load(); await loadDetails(); });
    }
  }
  return { show(next, admin) {
    if (!admin) next = '';
    if (next === view && locale === language()) return;
    generation++; clearTimeout(timer); busy = false; view = next; locale = language(); state = undefined; statusPanel = undefined;
    if (!view) { root.replaceChildren(); return; }
    render();
    if (view === 'updates') {
      const epoch = generation;
      perform(async () => { await loadUpdate(); if (epoch === generation) render(); });
      async function poll() {
        if (epoch !== generation) return;
        try { if (!busy) await loadUpdate(); } catch { if (epoch === generation) message.textContent = t('failed'); }
        if (epoch === generation) timer = setTimeout(poll, 2000);
      }
      timer = setTimeout(poll, 2000);
    }
  } };
}
