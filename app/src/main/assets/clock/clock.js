(() => {
  'use strict';
  const timezone = 'Europe/Bratislava';
  const clock = document.getElementById('clock');
  const timeFormat = new Intl.DateTimeFormat('sk-SK', {timeZone: timezone, hour: '2-digit', minute: '2-digit', hourCycle: 'h23'});
  const dateFormat = new Intl.DateTimeFormat('sk-SK', {timeZone: timezone, weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'});
  function update() {
    const now = new Date();
    const parts = timeFormat.formatToParts(now);
    for (const [id, type] of [['hours', 'hour'], ['minutes', 'minute']]) {
      const node = document.getElementById(id), value = parts.find(p => p.type === type).value;
      if (node.textContent !== value) node.textContent = value;
    }
    clock.dateTime = now.toISOString();
    document.getElementById('date').textContent = dateFormat.format(now);
  }
  update();
  setInterval(update, 1000);
})();
