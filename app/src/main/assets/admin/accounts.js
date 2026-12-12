const copy = {
  sk: {
    forgot: 'Zabudnuté heslo', backLogin: 'Späť na prihlásenie', recover: 'Nastaviť nové heslo', recoveryHelp: 'Na TV odomknite nastavenia PIN-om. V časti Webová administrácia vyberte Obnoviť webové heslo pri svojom účte. Sem zadajte zobrazené meno, jednorazový kód a nové heslo.', recovery_unavailable: 'Kód obnovy je nesprávny, vypršal alebo bol zrušený. Vytvorte nový cez odomknuté nastavenia TV.',
    changePassword: 'Zmeniť heslo', currentPassword: 'Súčasné heslo', newPassword: 'Nové heslo', passwordChanged: 'Heslo zmenené. Ostatné relácie boli odhlásené.',
    users: 'Účty', account: 'Používateľské meno', password: 'Heslo', code: '6-miestny kód z TV',
    login: 'Prihlásiť sa', setup: 'Vytvoriť prvého administrátora', logout: 'Odhlásiť sa',
    setupHelp: 'Pred zadaním kódu porovnajte odtlačok certifikátu s odtlačkom na obrazovke ParkSnow.',
    ready: 'Prihláste sa a spravujte prehrávanie na obrazovke.', loading: 'Overujem nastavenie účtov…', retry: 'Skúsiť znova',
    addUser: 'Pridať účet', remove: 'Odstrániť účet', role: 'Rola',
    rules: 'Meno má 3 až 32 znakov. Heslo musí mať aspoň 12 znakov.',
    confirmDelete: 'Odstrániť tento účet a ukončiť jeho relácie?', saved: 'Účty aktualizované.',
    invalid_credentials: 'Meno alebo heslo je nesprávne.',
    invalid_setup_code: 'Kód nastavenia je nesprávny.',
    setup_expired: 'Kód vypršal. Zastavte a znova spustite server na zariadení.',
    already_configured: 'Prvý účet už existuje. Prihláste sa.',
    invalid_account: 'Skontrolujte meno, dĺžku hesla a zvolenú rolu.',
    account_conflict: 'Účet už existuje alebo ho nemožno odstrániť.',
    rate_limited: 'Príliš veľa pokusov. Počkajte päť minút.',
    auth_busy: 'Prebieha ďalšie overovanie. Skúste znova.',
    forbidden: 'Táto akcia vyžaduje rolu Admin.',
    unavailable: 'Server neodpovedá. Skontrolujte spojenie a skúste znova.',
  },
  en: {
    forgot: 'Forgot password', backLogin: 'Back to sign in', recover: 'Set new password', recoveryHelp: 'Unlock TV settings with your PIN. Under Web administration, choose Recover web password for your account. Enter the displayed username, one-time code and a new password here.', recovery_unavailable: 'The recovery code is incorrect, expired or cancelled. Create a new code in the unlocked TV settings.',
    changePassword: 'Change password', currentPassword: 'Current password', newPassword: 'New password', passwordChanged: 'Password changed. Other sessions were signed out.',
    users: 'Accounts', account: 'Username', password: 'Password', code: '6-digit code from the TV',
    login: 'Sign in', setup: 'Create the first administrator', logout: 'Sign out',
    setupHelp: 'Before entering the code, compare the certificate fingerprint with the one on the ParkSnow screen.',
    ready: 'Sign in to manage playback on your display.', loading: 'Checking account setup…', retry: 'Try again',
    addUser: 'Add account', remove: 'Delete account', role: 'Role',
    rules: 'Usernames have 3 to 32 characters. Passwords must have at least 12 characters.',
    confirmDelete: 'Delete this account and end its sessions?', saved: 'Accounts updated.',
    invalid_credentials: 'Incorrect username or password.',
    invalid_setup_code: 'Incorrect setup code.',
    setup_expired: 'The code expired. Stop and start the server on the device.',
    already_configured: 'The first account already exists. Sign in.',
    invalid_account: 'Check the username, password length and selected role.',
    account_conflict: 'The account already exists or cannot be deleted.',
    rate_limited: 'Too many attempts. Wait five minutes.',
    auth_busy: 'Another sign-in is being processed. Try again.',
    forbidden: 'This action requires the Admin role.',
    unavailable: 'The server is not responding. Check the connection and try again.',
  },
};

export function accountText(language, key) {
  return copy[language][key];
}

function element(tag, text, className) {
  const node = document.createElement(tag);
  if (text) node.textContent = text;
  if (className) node.className = className;
  return node;
}

function control(text, name, type, autocomplete) {
  const label = element('label', text, 'field');
  const input = element('input');
  input.name = name;
  input.type = type;
  input.required = true;
  input.autocomplete = autocomplete;
  input.maxLength = name === 'password' ? 128 : name === 'code' ? 16 : 32;
  input.spellcheck = false;
  if (name === 'code') {
    input.inputMode = 'numeric';
    input.autocapitalize = 'off';
    input.pattern = '[0-9\\s]{6,16}';
    input.placeholder = '123 456';
    input.classList.add('setup-code-input');
  }
  label.append(input);
  return label;
}

function button(text, action, className = 'secondary') {
  const node = element('button', text, className);
  node.type = 'button';
  node.addEventListener('click', action);
  return node;
}

export function mountAccounts(root, panel, { request, publicRequest, language, onSession, onLogout }) {
  let setup;
  let recovering = false;
  let mode = '';
  let lastLanguage;
  let who;
  let generation = 0;
  let users = [];
  let notice;
  let problem;
  const t = key => accountText(language(), key) || accountText(language(), 'unavailable');

  function message(node, text, isError = false) {
    node.textContent = text || '';
    node.classList.toggle('error', isError);
  }

  async function checkSetup() {
    try {
      const flags = await publicRequest('/auth/state');
      setup = flags.setupRequired;
      if (!who) renderConnection();
    } catch (error) {
      root.replaceChildren(element('p', t(error.message), 'error'), button(t('retry'), checkSetup));
    }
  }

  function renderConnection() {
    const status = element('p', '', 'content-message');
    status.setAttribute('role', 'status');
    if (who) {
      root.replaceChildren(element('p', `${who.username} · ${who.role === 'ADMIN' ? 'Admin' : 'Editor'}`),
        button(t('logout'), onLogout));
      const form = element('form', '', 'content-stack');
      const current = control(t('currentPassword'), 'currentPassword', 'password', 'current-password');
      const next = control(t('newPassword'), 'newPassword', 'password', 'new-password');
      current.querySelector('input').maxLength = 128;
      next.querySelector('input').maxLength = 128; next.querySelector('input').minLength = 12;
      const submit = element('button', t('changePassword')); submit.type = 'submit';
      form.append(current, next, submit, status); root.append(form);
      form.onsubmit = async event => {
        event.preventDefault(); submit.disabled = true;
        const body = Object.fromEntries(new FormData(form));
        try {
          const session = await request('/auth/password', 'POST', body);
          form.reset(); onSession(session);
          const success = element('p', t('passwordChanged')); success.setAttribute('role', 'status'); root.append(success);
        } catch (error) { message(status, t(error.message), true); }
        finally { submit.disabled = false; }
      };
      return;
    }
    if (setup === undefined) {
      root.replaceChildren(element('p', t('loading')));
      return;
    }
    const form = element('form', '', 'content-stack');
    const username = control(t('account'), 'username', 'text', 'username');
    const password = control(t(recovering ? 'newPassword' : 'password'), 'password', 'password', setup || recovering ? 'new-password' : 'current-password');
    const submit = element('button', t(recovering ? 'recover' : setup ? 'setup' : 'login'));
    form.append(username, password);
    if (setup || recovering) {
      password.querySelector('input').minLength = 12;
      form.append(control(t('code'), 'code', 'text', 'one-time-code'), element('p', t('rules')));
    }
    form.append(submit);
    if (!setup) form.append(button(t(recovering ? 'backLogin' : 'forgot'), () => { recovering = !recovering; renderConnection(); }));
    form.addEventListener('submit', async event => {
      event.preventDefault();
      submit.disabled = true;
      status.textContent = '';
      const data = Object.fromEntries(new FormData(form));
      form.elements.password.value = '';
      if (form.elements.code) form.elements.code.value = '';
      try {
        const session = await publicRequest(recovering ? '/auth/recover' : setup ? '/auth/setup' : '/auth/login', 'POST', data);
        setup = false; recovering = false;
        onSession(session);
      } catch (error) {
        message(status, t(error.message), true);
        if (error.message === 'already_configured') {
          setup = false;
          renderConnection();
        }
      } finally {
        submit.disabled = false;
      }
    });
    root.replaceChildren(element('p', t(recovering ? 'recoveryHelp' : setup ? 'setupHelp' : 'ready')), form, status);
    if (matchMedia('(pointer: fine)').matches && document.activeElement === document.body) {
      form.elements.username.focus();
    }
  }

  async function loadUsers() {
    const current = ++generation;
    try {
      const response = await request('/users');
      if (current !== generation) return;
      users = response.users;
      problem = undefined;
    } catch (error) {
      if (current !== generation) return;
      problem = error.message;
    }
    renderUsers();
  }

  function renderUsers() {
    if (mode !== 'users' || who?.role !== 'ADMIN') return;
    const status = element('p', '', 'content-message');
    status.setAttribute('role', 'status');
    if (problem || notice) message(status, t(problem || notice), Boolean(problem));
    const list = element('div', '', 'content-stack');
    for (const user of users) {
      const row = element('div', '', 'record');
      row.append(element('strong', user.username), element('span', user.role === 'ADMIN' ? 'Admin' : 'Editor'));
      if (user.username !== who.username) {
        row.append(button(t('remove'), async event => {
          if (!window.confirm(t('confirmDelete'))) return;
          const trigger = event.currentTarget;
          trigger.disabled = true;
          try {
            await request('/users', 'DELETE', { username: user.username });
            notice = 'saved';
            await loadUsers();
          } catch (error) {
            message(status, t(error.message), true);
          } finally {
            trigger.disabled = false;
          }
        }, 'danger'));
      }
      list.append(row);
    }
    const form = element('form', '', 'panel content-stack');
    const name = control(t('account'), 'username', 'text', 'off');
    const password = control(t('password'), 'password', 'password', 'new-password');
    password.querySelector('input').minLength = 12;
    const roleLabel = element('label', t('role'), 'field');
    const roles = element('select');
    roles.name = 'role';
    for (const role of ['EDITOR', 'ADMIN']) {
      const option = element('option', role === 'ADMIN' ? 'Admin' : 'Editor');
      option.value = role;
      roles.append(option);
    }
    roleLabel.append(roles);
    const submit = element('button', t('addUser'));
    form.append(name, password, roleLabel, element('p', t('rules')), submit);
    form.addEventListener('submit', async event => {
      event.preventDefault();
      submit.disabled = true;
      const data = Object.fromEntries(new FormData(form));
      form.elements.password.value = '';
      try {
        await request('/users', 'POST', data);
        notice = 'saved';
        await loadUsers();
      } catch (error) {
        message(status, t(error.message), true);
      } finally {
        submit.disabled = false;
      }
    });
    panel.replaceChildren(element('h1', t('users')), status, list, form);
  }

  return {
    show(view, user) {
      const changed = who !== user || lastLanguage !== language();
      const entered = mode !== view;
      if (who && !user) {
        ++generation;
        users = [];
        notice = undefined;
        problem = undefined;
        panel.replaceChildren();
      }
      who = user;
      mode = view;
      lastLanguage = language();
      if (changed) renderConnection();
      if (mode === 'users' && who?.role === 'ADMIN') {
        if (entered || changed) renderUsers();
        if (entered) loadUsers();
      }
    },
    start: checkSetup,
  };
}
