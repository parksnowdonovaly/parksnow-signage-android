import { contentText, mountContent } from '/assets/content.js';

const messages = {
  sk: {
    overview: 'Prehľad', connection: 'Pripojenie', language: 'Jazyk', appearance: 'Vzhľad',
    system: 'Systém', light: 'Svetlý', dark: 'Tmavý', device: 'Lokálne zariadenie',
    summary: 'Aktuálny stav lokálneho servera ParkSnow.', refresh: 'Obnoviť',
    version: 'Verzia aplikácie', port: 'Port HTTP', uptime: 'Doba behu servera',
    tokenHelp: 'V aplikácii ParkSnow vyberte Zobraziť token API a zadajte ho sem.',
    token: 'Token API', connect: 'Pripojiť', disconnect: 'Odpojiť',
    idle: 'Odpojené', loading: 'Pripája sa', online: 'Pripojené', error: 'Nedostupné',
    rejected: 'Token je neplatný alebo sa server reštartoval. Zadajte aktuálny token.',
    unavailable: 'Server neodpovedá. Skontrolujte spojenie a skúste znova.',
    checked: 'Overené o',
  },
  en: {
    overview: 'Overview', connection: 'Connection', language: 'Language', appearance: 'Appearance',
    system: 'System', light: 'Light', dark: 'Dark', device: 'Local device',
    summary: 'Current status of the local ParkSnow server.', refresh: 'Refresh',
    version: 'App version', port: 'HTTP port', uptime: 'Server uptime',
    tokenHelp: 'Select Show API token in the ParkSnow app and enter the token here.',
    token: 'API token', connect: 'Connect', disconnect: 'Disconnect',
    idle: 'Disconnected', loading: 'Connecting', online: 'Connected', error: 'Unavailable',
    rejected: 'The token is invalid or the server restarted. Enter the current token.',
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
let token = '';
let authenticated = false;
let currentRequest;
let retry;
let state = 'idle';
let errorKey;
let snapshot;
let checkedAt;
const t = key => messages[language][key] ?? contentText(language, key);
const contentTabs = new Set(['media', 'playlists', 'schedule']);
const content = mountContent(element('content-view'), { request, uploadRequest, language: () => language });

async function request(path, method = 'GET', data, binary = false) {
  const credential = token;
  const response = await fetch('/api/v1' + path, {
    method,
    headers: {
      Authorization: `Bearer ${credential}`,
      ...(data === undefined ? {} : { 'Content-Type': 'application/json' }),
    },
    body: data === undefined ? undefined : JSON.stringify(data),
    cache: 'no-store',
    credentials: 'omit',
    signal: AbortSignal.timeout(10000),
  });
  if (response.status === 401) {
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
  element('connect').hidden = Boolean(token);
  element('token-help').hidden = Boolean(token);
  element('disconnect').hidden = !token;
  element('refresh').disabled = !token || Boolean(currentRequest);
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
  authenticated = false;
  if (location.hash !== '#connection') location.hash = 'connection';
  snapshot = undefined;
  checkedAt = undefined;
  state = nextError ? 'error' : 'idle';
  errorKey = nextError;
  render();
  element('token').focus();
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
    authenticated = true;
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
  element('theme').value = document.documentElement.dataset.theme || 'system';
}

function updateNavigation() {
  const view = location.hash.slice(1);
  const expanded = contentTabs.has(view);
  const section = expanded || view === 'connection' ? location.hash : '#overview';
  element('overview').hidden = expanded || view === 'connection';
  element('connection').hidden = expanded;
  element('content-view').hidden = !expanded;
  content.show(expanded ? view : '', authenticated);
  for (const link of document.querySelectorAll('.nav-link')) {
    if (link.hash === section) link.setAttribute('aria-current', 'location');
    else link.removeAttribute('aria-current');
  }
}

element('connect').addEventListener('submit', event => {
  event.preventDefault();
  const field = element('token');
  token = field.value.trim();
  if (!token) return;
  field.value = '';
  state = 'loading';
  errorKey = undefined;
  element('disconnect').hidden = false;
  element('disconnect').focus();
  refresh();
});
element('disconnect').addEventListener('click', () => clearConnection());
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
