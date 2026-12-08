export function mountRotation(root, { request, language }) {
  let shown = false, locale = '', epoch = 0;
  const n = (tag, text = '', cls = '') => { const e = document.createElement(tag); e.textContent = text; e.className = cls; return e; };
  return { show(open) {
    if (shown === open && locale === language()) return;
    shown = open; locale = language(); const generation = ++epoch;
    root.replaceChildren(); if (!open) return;
    const sk = locale === 'sk';
    const text = sk ? ['Podiel reklamného času', 'Automatické striedanie je vypnuté. Zapnutie bude možné až po overení prepínania oboma smermi na Philipse.', 'Podiel ParkSnow (%)', 'Dĺžka cyklu (minúty)', 'Začiatok', 'Koniec', 'Uložiť plán', 'Plán uložený. Automatické prepínanie zostáva vypnuté.'] : ['Advertising time share', 'Automatic rotation is disabled until switching in both directions is verified on the Philips display.', 'ParkSnow share (%)', 'Cycle length (minutes)', 'Start', 'End', 'Save plan', 'Plan saved. Automatic switching remains disabled.'];
    const form = n('form', '', 'panel content-stack'); form.append(n('h2', text[0]), n('p', text[1]));
    const status = n('p'); status.setAttribute('role', 'status'); root.append(form);
    request('/rotation').then(data => {
      if (epoch !== generation) return;
      const fields = n('div', '', 'fields'), inputs = {};
      ['parksnowPercent', 'cycleMinutes', 'start', 'end'].forEach((key, index) => {
        const label = n('label', text[index + 2], 'field'), input = n('input'); input.type = index < 2 ? 'number' : 'time'; input.required = true; input.value = data[key];
        if (index < 2) { input.min = index === 0 ? 0 : 5; input.max = index === 0 ? 100 : 1440; input.step = 1; }
        inputs[key] = input; label.append(input); fields.append(label);
      });
      const days = n('fieldset', '', 'days'), selected = new Set(data.days);
      (sk ? ['Po','Ut','St','Št','Pi','So','Ne'] : ['Mon','Tue','Wed','Thu','Fri','Sat','Sun']).forEach((day, i) => {
        const label = n('label', day), input = n('input'); input.type = 'checkbox'; input.checked = selected.has(i + 1);
        input.onchange = () => input.checked ? selected.add(i + 1) : selected.delete(i + 1); label.append(input); days.append(label);
      });
      const preview = n('p');
      const update = () => { const cycle = Number(inputs.cycleMinutes.value), percent = Number(inputs.parksnowPercent.value); preview.textContent = `${sk ? 'Plánovaný čas' : 'Planned time'}: ParkSnow ${(cycle * percent / 100).toFixed(2)} min · QEX ${(cycle * (100 - percent) / 100).toFixed(2)} min`; };
      fields.addEventListener('input', update); update();
      const save = n('button', text[6]); save.type = 'submit'; form.append(fields, days, preview, n('p', sk ? 'Tento výpočet nie je evidenciou skutočne odvysielaných reklám. Čas zobrazovania QEX zatiaľ nie je overiteľný.' : 'This calculation is not proof of actual advertisement playback. QEX visibility cannot yet be verified.'), save, status);
      form.onsubmit = async event => {
        event.preventDefault(); save.disabled = true;
        try {
          await request('/rotation', 'PUT', { enabled: false, parksnowPercent: Number(inputs.parksnowPercent.value), cycleMinutes: Number(inputs.cycleMinutes.value), days: [...selected], start: inputs.start.value, end: inputs.end.value });
          status.textContent = text[7];
        } catch { status.textContent = sk ? 'Skontrolujte percentá, dĺžku cyklu, dni a časy.' : 'Check percentages, cycle length, days and times.'; }
        finally { save.disabled = false; }
      };
    }).catch(() => { if (epoch === generation) form.append(n('p', sk ? 'Načítanie zlyhalo.' : 'Loading failed.')); });
  } };
}
