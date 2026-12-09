const labels = {
  sk: {
    overlayTitle: 'Prekrytie vlastnými reklamami', overlayHelp: 'Experimentálny režim. Najprv na TV otvorte QEX alebo inú aplikáciu. Naše reklamy sa budú opakovať až do vypnutia prekrytia, bez časového limitu a bez prepínania zdroja. Na Philipse zatiaľ neoverené.',
    overlaySound: 'Prekrytie je bez zvuku a nepreberá zvukové oprávnenie. Zvuk aplikácie pod ním môže zostať počuteľný. Jej prehrávanie a výkazy nevieme overiť.',
    overlayPermission: 'Na TV v Nastaveniach → Obrazovka povoľte zobrazovanie nad inými aplikáciami.',
    overlayStart: 'Spustiť prekrytie', overlayStop: 'Vypnúť prekrytie', overlayRefresh: 'Obnoviť stav',
    overlayActive: 'Prekrytie zapnuté · bez časového limitu', overlayInactive: 'Prekrytie vypnuté',
    overlayConfirm: 'Spustiť nepretržité prekrytie nad aktuálnou aplikáciou? Vypnete ho tu alebo otvorením ParkSnow na TV. Prehrávanie aplikácie pod prekrytím nie je overené.',
    overlay_started: 'Prekrytie spustené. Overte obraz na zariadení.', overlay_stopped: 'Prekrytie vypnuté.',
    overlay_permission_required: 'Na TV povoľte zobrazovanie nad ostatnými aplikáciami.', overlay_open_other_app: 'Najprv na TV otvorte QEX alebo inú aplikáciu; potom spustite prekrytie z webu.',
    overlay_service_unavailable: 'Spustite lokálny server na TV.', overlay_screen_unavailable: 'Najprv zobuďte a odomknite obrazovku.', overlay_window_failed: 'Android nepovolil vytvorenie prekrytia. Skontrolujte oprávnenie na TV.', overlay_timeout: 'Požiadavka vypršala. Obnovte stav prekrytia.',

    powerOn: 'Zapnúť obrazovku', powerOff: 'Vypnúť obrazovku', powerConfirm: 'Poslať príkaz napájania? Vypnutie môže prerušiť aj QEX a dostupnosť webu.', powerHelp: 'Príkazy napájania vyžadujú samostatné jednorazové povolenie v nastaveniach na TV. Na opätovné zapnutie môže byť potrebný ovládač.', power_not_armed: 'Na TV povoľte jeden príkaz napájania.', power_confirmed: 'SICP potvrdilo požadovaný stav napájania.', power_unconfirmed: 'Príkaz bol prijatý, ale nový stav sa nepodarilo overiť. Skontrolujte obrazovku; príkaz sa neopakoval.',
    display: 'Obrazovka', settings: 'Pripojenie SICP', address: 'Adresa tohto zariadenia',
    monitor: 'ID monitora', save: 'Uložiť', read: 'Načítať stav', update: 'Obnoviť povolenie',
    model: 'Model', source: 'Zdroj', power: 'Napájanie', on: 'Zapnuté', off: 'Vypnuté',
    qex: 'Vrátiť sa na QEX', parksnow: 'Vyžiadať prehrávanie ParkSnow',
    help: 'Na obrazovke povoľte jeden návrat na QEX a potom obnovte povolenie tu.',
    armed: 'Jeden návrat je povolený.', unavailable: 'Spojenie s obrazovkou sa nepodarilo.',
    saved: 'Nastavenia uložené.', loading: 'Načítavam…',
    confirm: 'Odovzdať obrazovku existujúcemu zdroju Custom?',
    custom_confirmed: 'Obrazovka potvrdila zdroj Custom. Overte, či na obrazovke beží QEX.',
    notification_posted: 'Žiadosť bola odoslaná. Otvorte notifikáciu na zariadení alebo spustite ParkSnow z ponuky aplikácií.',
    notifications_unavailable: 'Notifikácie ParkSnow sú vypnuté. Otvorte prehrávač priamo na zariadení.',
    display_not_armed: 'Povolenie vypršalo alebo bolo použité. Povoľte návrat na obrazovke.',
    wrong_display: 'Odpovedal iný model než Philips 55BDL4650D.',
    display_off: 'Obrazovka je vypnutá. Zdroj sa nezmenil.',
    source_unconfirmed: 'Obrazovka nepotvrdila zdroj Custom. Overte stav na obrazovke.',
    command_unavailable: 'Firmvér tento príkaz neprijal. Použite ovládač.',
    display_rejected: 'Obrazovka príkaz odmietla. Použite ovládač.',
    display_timeout: 'Vypršal čas čakania na odpoveď. Overte stav obrazovky.',
    invalid_report: 'Odpoveď SICP nemožno bezpečne overiť.',
    invalid_display_config: 'Vyberte adresu tohto zariadenia a ID monitora od 1 do 255.',
    display_address_changed: 'Uložená adresa už nie je dostupná na tomto zariadení.',
    display_busy: 'Prebieha iná požiadavka na obrazovku.',
  },
  en: {
    overlayTitle: 'Own advertising overlay', overlayHelp: 'Experimental mode. Open QEX or another app on the TV first. Our content repeats until you stop the overlay, with no time limit or source switching. Not yet verified on Philips.',
    overlaySound: 'The overlay is muted and does not request audio focus. Audio from the underlying app may remain audible. Its playback and reporting cannot be verified.',
    overlayPermission: 'On the TV, open Settings → Display and allow display over other apps.',
    overlayStart: 'Start overlay', overlayStop: 'Stop overlay', overlayRefresh: 'Refresh status',
    overlayActive: 'Overlay active · no time limit', overlayInactive: 'Overlay inactive',
    overlayConfirm: 'Start continuous overlay over the current app? Stop it here or by opening ParkSnow on the TV. Underlying playback is unverified.',
    overlay_started: 'Overlay started. Check the physical display.', overlay_stopped: 'Overlay stopped.',
    overlay_permission_required: 'Allow display over other apps on the TV.', overlay_open_other_app: 'Open QEX or another app on the TV first, then start the overlay from the web.',
    overlay_service_unavailable: 'Start the local server on the TV.', overlay_screen_unavailable: 'Wake and unlock the screen first.', overlay_window_failed: 'Android could not create the overlay. Check the permission on the TV.', overlay_timeout: 'The request timed out. Refresh overlay status.',

    powerOn: 'Power on', powerOff: 'Power off', powerConfirm: 'Send the power command? Power off may interrupt QEX and web access.', powerHelp: 'Power commands require a separate one-time permission in TV settings. The remote control may be needed to power the display back on.', power_not_armed: 'Allow one power command on the TV.', power_confirmed: 'SICP confirmed the requested power state.', power_unconfirmed: 'Command acknowledged but the new state could not be verified. Check the display; the command was not repeated.',
    display: 'Display', settings: 'SICP connection', address: 'This device address',
    monitor: 'Monitor ID', save: 'Save', read: 'Read display status', update: 'Refresh approval',
    model: 'Model', source: 'Source', power: 'Power', on: 'On', off: 'Off',
    qex: 'Return to QEX', parksnow: 'Request ParkSnow playback',
    help: 'Allow one return to QEX on the display, then refresh approval here.',
    armed: 'One return is approved.', unavailable: 'Could not connect to the display.',
    saved: 'Settings saved.', loading: 'Loading…',
    confirm: 'Hand the screen back to its existing Custom source?',
    custom_confirmed: 'The display confirmed the Custom source. Check whether QEX is on screen.',
    notification_posted: 'Request sent. Open the notification on the device or launch ParkSnow from the apps list.',
    notifications_unavailable: 'ParkSnow notifications are disabled. Open the player directly on the device.',
    display_not_armed: 'Approval expired or was used. Allow a return on the display.',
    wrong_display: 'The responding model is not a Philips 55BDL4650D.',
    display_off: 'The display is off. Its source was unchanged.',
    source_unconfirmed: 'The display did not confirm Custom. Check the screen.',
    command_unavailable: 'The firmware did not accept the command. Use the remote control.',
    display_rejected: 'The display rejected the command. Use the remote control.',
    display_timeout: 'The display did not reply in time. Check the screen.',
    invalid_report: 'The SICP response could not be verified.',
    invalid_display_config: 'Select this device address and a monitor ID from 1 to 255.',
    display_address_changed: 'The saved address is no longer available on this device.',
    display_busy: 'Another display request is in progress.',
  },
};

export const displayText = (language, key) => labels[language][key];

function node(tag, text, className) {
  const part = document.createElement(tag);
  if (text) part.textContent = text;
  if (className) part.className = className;
  return part;
}

export function mountDisplay(root, { request, language }) {
  let visible = false;
  let previousLanguage;
  let config;
  let reading;
  let message;
  let busy = false;
  let nonce = 0;
  const t = key => displayText(language(), key) || displayText(language(), 'unavailable');

  const button = (text, action, disabled = false) => {
    const control = node('button', t(text), 'secondary');
    control.type = 'button';
    control.disabled = disabled || busy;
    control.addEventListener('click', action);
    return control;
  };

  async function perform(action) {
    if (busy) return;
    const generation = nonce;
    busy = true;
    message = undefined;
    render();
    try {
      const result = await action();
      if (generation === nonce && result) message = { text: result, error: false };
    } catch (error) {
      if (generation === nonce) {
        if (error.message === 'display_not_armed' && config) config.qexArmed = false;
        message = { text: error.message, error: true };
      }
    } finally {
      if (generation === nonce) {
        busy = false;
        render();
      }
    }
  }

  async function load() {
    const generation = nonce;
    const value = await request('/display');
    if (generation === nonce) config = value;
  }

  function render() {
    if (!visible) return;
    const status = node('p', message ? t(message.text) : busy ? t('loading') : '',
      `content-message${message?.error ? ' error' : ''}`);
    status.setAttribute('role', 'status');
    root.replaceChildren(node('h1', t('display')), status);
    if (!config) {
      root.append(button('update', () => perform(load)));
      return;
    }

    const settings = node('section', '', 'panel content-stack');
    settings.append(node('h2', t('settings')));
    const fields = node('div', '', 'fields');
    const addressLabel = node('label', t('address'), 'field');
    const address = node('select');
    for (const host of config.targets) {
      const option = node('option', host);
      option.value = host;
      address.append(option);
    }
    address.value = config.host;
    address.disabled = busy;
    addressLabel.append(address);
    const monitorLabel = node('label', t('monitor'), 'field');
    const monitor = node('input');
    monitor.type = 'number';
    monitor.min = 1;
    monitor.max = 255;
    monitor.value = config.monitorId;
    monitor.disabled = busy;
    monitorLabel.append(monitor);
    fields.append(addressLabel, monitorLabel, button('save', async () => {
      const data = { host: address.value, monitorId: monitor.valueAsNumber };
      await perform(async () => {
        const generation = nonce;
        const saved = await request('/display', 'PUT', data);
        if (generation === nonce) {
          config = saved;
          reading = undefined;
        }
        return 'saved';
      });
    }));
    settings.append(fields);

    const actions = node('section', '', 'panel content-stack');
    actions.append(node('p', t(config.qexArmed ? 'armed' : 'help')));
    const controls = node('div', '', 'actions');
    controls.append(
      button('read', () => perform(async () => {
        const generation = nonce;
        const result = await request('/display/status');
        if (generation === nonce) {
          reading = result;
          config.qexArmed = result.qexArmed;
        }
      })),
      button('update', () => perform(load)),
      button('qex', () => {
        if (!window.confirm(t('confirm'))) return;
        config.qexArmed = false;
        perform(async () => {
          const generation = nonce;
          const result = await request('/display/qex', 'POST');
          if (generation === nonce) reading = result;
          return result.result;
        });
      }, !config.qexArmed),
      button('parksnow', () => perform(async () => (await request('/display/parksnow', 'POST')).result)),
    );
    actions.append(controls, node('p', t('powerHelp')));
    for (const [label, command] of [['powerOn', 'on'], ['powerOff', 'off']]) controls.append(button(label, () => {
      if (!window.confirm(t('powerConfirm'))) return;
      config.powerArmed = false;
      perform(async () => (await request('/display/power/' + command, 'POST')).result);
    }, !config.powerArmed));
    if (reading) {
      const metrics = node('dl', '', 'metrics');
      const source = reading.source === 0x18 ? 'Custom' : `0x${reading.source.toString(16).padStart(2, '0')}`;
      for (const [label, value] of [['model', reading.model], ['power', t(reading.powered ? 'on' : 'off')], ['source', source]]) {
        const tile = node('div');
        tile.append(node('dt', t(label)), node('dd', value));
        metrics.append(tile);
      }
      actions.append(metrics);
    }
    const overlay = node('section', '', 'panel content-stack');
    const state = config.overlay || {};
    overlay.append(node('h2', t('overlayTitle')), node('p', t('overlayHelp')),
      node('strong', t(state.active ? 'overlayActive' : 'overlayInactive')),
      node('p', t('overlaySound')));
    if (!state.permissionGranted) overlay.append(node('p', t('overlayPermission')));
    const overlayActions = node('div', '', 'actions');
    const changeOverlay = action => perform(async () => {
      const generation = nonce;
      const result = await request('/display/overlay/' + action, 'POST');
      if (generation === nonce) config.overlay = result;
      return result.result;
    });
    overlayActions.append(button('overlayStart', () => {
      if (window.confirm(t('overlayConfirm'))) changeOverlay('start');
    }, state.active || !state.permissionGranted),
    button('overlayStop', () => changeOverlay('stop')),
    button('overlayRefresh', () => perform(load)));
    overlay.append(overlayActions);
    root.append(overlay, settings, actions);
  }

  return {
    show(open, signedIn) {
      const entering = open && !visible;
      const languageChanged = previousLanguage !== language();
      visible = open;
      previousLanguage = language();
      if (!signedIn) {
        ++nonce;
        config = reading = message = undefined;
        busy = false;
        root.replaceChildren();
      } else if (entering) perform(load);
      else if (open && languageChanged) render();
    },
  };
}
