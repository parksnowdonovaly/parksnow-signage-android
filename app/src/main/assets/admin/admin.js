import { mountDeviceSettings, deviceMetrics, playbackButtons } from '/assets/device.js';
import { maintenanceText, mountMaintenance } from '/assets/maintenance.js';

import { contentText, mountContent } from '/assets/content.js';

import { accountText, mountAccounts } from '/assets/accounts.js';

import { displayText, mountDisplay } from '/assets/display.js';

import { mountAnnouncements } from "/assets/announcements.js";

const messages = {
  sk: {
    authorCredit: 'Systém vytvoril Timotej Kozaňák',
    navAnnouncements: 'Oznamy', navPlayback: 'Plán prehrávania', navDisplays: 'Televízory', navSettings: 'Nastavenia', navSystem: 'O systéme', navAccount: 'Môj účet', navContent: 'Obsah', navManagement: 'Správa', signInTitle: 'Vitajte späť', overview: 'Prehľad', connection: 'Pripojenie', language: 'Jazyk', appearance: 'Vzhľad',
    system: 'Systém', light: 'Svetlý', dark: 'Tmavý', device: 'Lokálne zariadenie',
    summary: 'Aktuálny stav lokálneho servera ParkSnow.', refresh: 'Obnoviť',
    version: 'Verzia aplikácie', port: 'Port HTTPS', uptime: 'Doba behu servera',
    idle: 'Odpojené', loading: 'Pripája sa', online: 'Pripojené', error: 'Nedostupné',
    rejected: 'Relácia vypršala. Prihláste sa znova.',
    unavailable: 'Server neodpovedá. Skontrolujte spojenie a skúste znova.',
    checked: 'Overené o',
  },
  en: {
    authorCredit: 'System created by Timotej Kozaňák',
    navAnnouncements: 'Announcements', navPlayback: 'Playback plan', navDisplays: 'Displays', navSettings: 'Settings', navSystem: 'System info', navAccount: 'My account', navContent: 'Content', navManagement: 'Management', signInTitle: 'Welcome back', overview: 'Overview', connection: 'Connection', language: 'Language', appearance: 'Appearance',
    system: 'System', light: 'Light', dark: 'Dark', device: 'Local device',
    summary: 'Current status of the local ParkSnow server.', refresh: 'Refresh',
    version: 'App version', port: 'HTTPS port', uptime: 'Server uptime',
    idle: 'Disconnected', loading: 'Connecting', online: 'Connected', error: 'Unavailable',
    rejected: 'Your session expired. Sign in again.',
    unavailable: 'The server is not responding. Check the connection and try again.',
    checked: 'Checked at',
  },
};

const element = id => document.getElementById(id);
const preferences = {
  get(key) {
    try { return localStorage.getItem(key); } catch { return null; }
  },
  set(key, value) {
    try { localStorage.setItem(key, value); } catch { /* Preferences are optional. */ }
  },
};
let language = preferences.get('parksnow-language') === 'en' ? 'en' : 'sk';
// Keep only the opaque credential in this tab; account identity is always read from the server.
const sessionKey = 'parksnow-session';
function storedSession(value) {
  try {
    if (value === undefined) return sessionStorage.getItem(sessionKey) || '';
    if (value) sessionStorage.setItem(sessionKey, value);
    else sessionStorage.removeItem(sessionKey);
  } catch { /* Storage may be disabled; normal in-memory sign-in still works. */ }
  return '';
}
let token = '';
let user;
let currentRequest;
let retry;
let state = 'idle';
let errorKey;
let snapshot;
let checkedAt;
const t = key => messages[language][key] ?? contentText(language, key) ?? accountText(language, key) ?? displayText(language, key) ?? maintenanceText(language, key);
const deviceSettings = mountDeviceSettings(element('device-settings'), { request, language: () => language });
const contentTabs = new Set(['media']);
const content = mountContent(element('content-view'), { request, uploadRequest, language: () => language });

const accounts = mountAccounts(element('account-connection'), element('users-view'), {
  request, publicRequest, language: () => language, onSession: signedIn, onLogout: signOut,
});

function signedIn(session) {
  token = session.token;
  storedSession(token);
  user = session.user;
  state = 'loading';
  errorKey = undefined;
  if (location.hash === '#connection') location.hash = 'media';
  refresh();
}

async function signOut() {
  const credential = token;
  storedSession('');
  try {
    await request('/auth/logout', 'POST');
  } catch {
    // Clear the browser copy even when the server cannot be reached.
  } finally {
    if (token === credential) clearConnection();
  }
}

function publicRequest(path, method = 'GET', data) {
  return request(path, method, data, false, false);
}

const display = mountDisplay(element('display-view'), { request, language: () => language });

const announcements = mountAnnouncements(element('announcements-view'), request, () => language);

const maintenance = mountMaintenance(element('maintenance-view'), { request, language: () => language, onRestored: text => { clearConnection(); alert(text); } });

async function request(path, method = 'GET', data, binary = false, authenticated = true) {
  const credential = token;
  const response = await fetch('/api/v1' + path, {
    method,
    headers: {
      ...(authenticated ? { Authorization: `Bearer ${credential}` } : {}),
      ...(data === undefined ? {} : { 'Content-Type': 'application/json' }),
    },
    body: data === undefined ? undefined : JSON.stringify(data),
    cache: 'no-store',
    credentials: 'omit',
    signal: path.endsWith('/file') ? undefined : AbortSignal.timeout(path.startsWith('/maintenance') ? 60000 : path.startsWith('/display') ? 16000 : 10000),
  });
  if (authenticated && response.status === 401) {
    if (token === credential) clearConnection('rejected');
    throw new Error('unauthorized');
  }
  if (!response.ok) throw new Error((await response.json()).error ?? 'unavailable');
  return binary ? response : response.json();
}

function uploadRequest(file, onProgress) {
  const credential = token;
  const xhr = new XMLHttpRequest();
  const promise = new Promise((resolve, reject) => {
    xhr.open('POST', '/api/v1/media');
    xhr.setRequestHeader('Authorization', `Bearer ${credential}`);
    xhr.setRequestHeader('Content-Type', 'application/octet-stream');
    xhr.setRequestHeader('X-Media-Name', encodeURIComponent(file.name));
    xhr.responseType = 'json';
    xhr.upload.onprogress = event => {
      if (event.lengthComputable) onProgress(100 * event.loaded / event.total);
    };
    xhr.onload = () => {
      if (xhr.status === 401 && token === credential) clearConnection('rejected');
      if (xhr.status === 201) resolve(xhr.response);
      else reject(new Error(xhr.response?.error ?? 'unavailable'));
    };
    xhr.onerror = xhr.onabort = () => reject(new Error('unavailable'));
    xhr.send(file);
  });
  return { promise, abort: () => xhr.abort() };
}

function render() {
  document.documentElement.lang = language;
  for (const node of document.querySelectorAll('[data-i18n]')) node.textContent = t(node.dataset.i18n);
  element('status').dataset.state = state;
  if (element('status').textContent !== t(state)) element('status').textContent = t(state);
  element('error').hidden = !errorKey;
  element('error').textContent = errorKey ? t(errorKey) : '';
  element('refresh').disabled = !token || Boolean(currentRequest);
  deviceMetrics(element('device-metrics'), snapshot, language);
  element('device-name').textContent = snapshot?.deviceName || t('device');
  element('overview-player').replaceChildren(playbackButtons({ request, language: () => language, onError: message => { element('player-message').textContent = message; } }));
  element('version').textContent = snapshot?.version || '—';
  element('port').textContent = snapshot?.port ?? '—';
  element('uptime').textContent = snapshot ? formatUptime(snapshot.uptimeSeconds) : '—';
  element('updated').hidden = !checkedAt;
  updateNavigation();
  element('updated').textContent = checkedAt ? `${t('checked')} ${checkedAt.toLocaleTimeString(language)}` : '';
}

function formatUptime(seconds) {
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor(seconds / 60) % 60;
  const remainder = seconds % 60;
  return [hours, minutes, remainder].map(part => String(part).padStart(2, '0')).join(':');
}

function clearConnection(nextError) {
  currentRequest?.abort();
  currentRequest = undefined;
  clearTimeout(retry);
  token = '';
  storedSession('');
  user = undefined;
  if (location.hash !== '#connection') location.hash = 'connection';
  snapshot = undefined;
  checkedAt = undefined;
  state = nextError ? 'error' : 'idle';
  errorKey = nextError;
  render();
  element('account-connection').querySelector('input')?.focus();
}

async function refresh() {
  if (!token || currentRequest) return;
  clearTimeout(retry);
  const request = new AbortController();
  currentRequest = request;
  const timeout = setTimeout(() => request.abort(), 5000);
  render();
  try {
    const response = await fetch('/api/v1/status', {
      headers: { Authorization: `Bearer ${token}` },
      credentials: 'omit',
      cache: 'no-store',
      signal: request.signal,
    });
    if (currentRequest !== request) return;
    if (response.status === 401) {
      clearConnection('rejected');
      return;
    }
    if (!response.ok) throw new Error('Status unavailable');
    const data = await response.json();
    if (currentRequest !== request) return;
    if (typeof data.version !== 'string' || !Number.isInteger(data.port) ||
        !Number.isSafeInteger(data.uptimeSeconds) || data.uptimeSeconds < 0) {
      throw new Error('Invalid status response');
    }
    snapshot = data;
    checkedAt = new Date();
    state = 'online';
    errorKey = undefined;
  } catch {
    if (currentRequest !== request) return;
    snapshot = undefined;
    checkedAt = undefined;
    state = 'error';
    errorKey = 'unavailable';
  } finally {
    clearTimeout(timeout);
    if (currentRequest === request) {
      currentRequest = undefined;
      render();
      retry = setTimeout(refresh, 15000);
    }
  }
}

function applyTheme(theme) {
  if (theme === 'light' || theme === 'dark') document.documentElement.dataset.theme = theme;
  else delete document.documentElement.dataset.theme;
  const active = document.documentElement.dataset.theme || 'system';
  element('theme').value = active;
  for (const button of document.querySelectorAll('[data-theme-option]')) {
    button.setAttribute('aria-pressed', String(button.dataset.themeOption === active));
  }
}

function updateNavigation() {
  const route = location.hash.slice(1);
  const view = user ? (['playlists', 'schedule'].includes(route) ? 'media' : route || 'media') : 'connection';
  document.body.classList.toggle('signed-out', !user);
  element('admin-navigation').hidden = !user;
  element('connection-title').textContent = t(user ? 'connection' : 'signInTitle');
  const admin = user?.role === 'ADMIN';
  const canOpen = !['users', 'display', 'updates', 'backup', 'diagnostics'].includes(view) || admin;
  const maintenanceOpen = canOpen && ['updates', 'backup', 'diagnostics'].includes(view);
  element('maintenance-view').hidden = !maintenanceOpen;
  maintenance.show(maintenanceOpen ? view : '', admin);
  const expanded = canOpen && contentTabs.has(view);
  const users = canOpen && view === 'users';
  const displayOpen = canOpen && view === 'display';
  const settings = view === 'settings';
  deviceSettings.show(settings && admin);
  const notices = view === 'announcements';
  element('announcements-view').hidden = !notices;
  announcements.show(notices, Boolean(user));
  element('settings-view').hidden = !settings;
  const section = maintenanceOpen || expanded || users || displayOpen || settings || notices || view === 'connection' ? '#' + view : '#overview';
  element('overview').hidden = maintenanceOpen || expanded || users || displayOpen || settings || notices || view === 'connection';
  element('connection').hidden = maintenanceOpen || expanded || users || displayOpen || settings || notices || (Boolean(user) && view !== 'connection');
  element('quick-links').hidden = !user;
  element('content-view').hidden = !expanded;
  element('users-view').hidden = !users;
  for (const link of document.querySelectorAll('[data-admin]')) link.hidden = !admin;
  content.show(expanded ? view : '', Boolean(user));
  accounts.show(users ? view : '', user);
  element('display-view').hidden = !displayOpen;
  display.show(displayOpen, admin);
  for (const link of document.querySelectorAll('.nav-link')) {
    if (link.hash === section) link.setAttribute('aria-current', 'location');
    else link.removeAttribute('aria-current');
  }
}

element('sidebar-logout').addEventListener('click', signOut);
for (const button of document.querySelectorAll('[data-theme-option]')) {
  button.addEventListener('click', () => {
    applyTheme(button.dataset.themeOption);
    preferences.set('parksnow-theme', button.dataset.themeOption);
  });
}
element('refresh').addEventListener('click', refresh);
element('language').value = language;
element('language').addEventListener('change', event => {
  language = event.target.value;
  preferences.set('parksnow-language', language);
  render();
});
element('theme').addEventListener('change', event => {
  applyTheme(event.target.value);
  preferences.set('parksnow-theme', event.target.value);
});
window.addEventListener('hashchange', updateNavigation);
applyTheme(preferences.get('parksnow-theme'));
updateNavigation();
render();

async function restoreSession() {
  const saved = storedSession();
  if (/^[A-Za-z0-9_-]{43}$/.test(saved)) {
    token = saved;
    try {
      const session = await request('/auth/session');
      if (token !== saved) return;
      if (!session.user || typeof session.user.username !== 'string' || !['ADMIN', 'EDITOR'].includes(session.user.role)) {
        clearConnection('rejected');
      } else {
        signedIn({ token: saved, user: session.user });
      }
    } catch (error) {
      // 401 already clears storage. A temporary outage must not discard a valid stored session.
      if (token === saved) {
        token = ''; state = 'error'; errorKey = 'unavailable'; render();
      }
    }
  } else if (saved) storedSession('');
  await accounts.start();
}
restoreSession();
