const text = {
  sk: { add: 'Pridať obsah', upload: 'Nahrať súbor', clock: 'Hodiny', duration: 'Dĺžka zobrazenia (sekundy)', cancel: 'Zrušiť', addClock: 'Pridať hodiny', choose: 'Vybrať súbory', drop: 'Presuňte sem videá alebo obrázky', formats: 'MP4, JPG, PNG a WebP · môžete vybrať viac súborov naraz', failed: 'Hodiny sa nepodarilo pridať. Skontrolujte spojenie a skúste znova.', close: 'Zavrieť', preview: 'Náhľad hodín ParkSnow', name: 'Hodiny · Donovaly' },
  en: { add: 'Add content', upload: 'Upload file', clock: 'Clock', duration: 'Display duration (seconds)', cancel: 'Cancel', addClock: 'Add clock', choose: 'Choose files', drop: 'Drop videos or images here', formats: 'MP4, JPG, PNG and WebP · multiple files supported', failed: 'Could not add the clock. Check the connection and try again.', close: 'Close', preview: 'ParkSnow clock preview', name: 'Clock · Donovaly' },
};
const n = (tag, text = '', cls = '') => { const e = document.createElement(tag); e.textContent = text; e.className = cls; return e; };
function icon(name) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  for (const [k,v] of Object.entries({ viewBox:'0 0 24 24', fill:'none', stroke:'currentColor', 'stroke-width':'2', 'stroke-linecap':'round', 'stroke-linejoin':'round', 'aria-hidden':'true', class:'ui-icon' })) svg.setAttribute(k,v);
  const path = document.createElementNS(svg.namespaceURI,'path');
  path.setAttribute('d', {clock:'M12 8v4l2 2M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0',upload:'M12 16V4m-4 4 4-4 4 4M8 16H5a4 4 0 0 1 0-8 7 7 0 0 1 14 0 4 4 0 0 1 0 8h-3',close:'m6 6 12 12M6 18 18 6',plus:'M12 5v14M5 12h14'}[name]); svg.append(path); return svg;
}
export function showAddContent({ language, upload, request, onClock }) {
  const t = text[language()]; const dialog = n('dialog','','add-content-dialog');
  dialog.setAttribute('aria-labelledby','add-content-title');
  const header = n('header'), title = n('h2',t.add); title.id='add-content-title';
  const close = n('button','','secondary add-close'); close.type='button'; close.setAttribute('aria-label',t.close); close.append(icon('close'));
  header.append(title,close);
  const main = n('div','','add-content-body'), tabs = n('div','','add-content-tabs'); tabs.setAttribute('role','tablist');
  const content = n('section'); content.id='add-content-panel'; content.setAttribute('role','tabpanel');
  const footer = n('footer'), cancel = n('button',t.cancel,'secondary'), submit = n('button'); cancel.type=submit.type='button';
  const message=n('p','','error'); message.setAttribute('role','alert');
  let selected='upload', busy=false, duration=10;
  const buttons={};
  const finish = () => { if(busy) return; dialog.close(); dialog.remove(); };
  close.onclick=cancel.onclick=finish;
  dialog.oncancel=event=>{event.preventDefault();finish();};
  function select(kind) {
    selected=kind; content.replaceChildren(); message.textContent='';
    for(const [key,button] of Object.entries(buttons)) {button.setAttribute('aria-selected',String(key===kind));button.tabIndex=key===kind?0:-1;}
    content.setAttribute('aria-labelledby','add-tab-'+kind);
    if(kind==='clock') {
      const frame=n('iframe','','add-clock-preview');frame.src='/clock/index.html';frame.title=t.preview;
      const label=n('label',t.duration,'add-duration'), input=n('input'); input.type='number'; input.min=1;input.max=300;input.step=1;input.required=true;input.value=duration;
      input.oninput=()=>{duration=input.valueAsNumber;};label.append(input);content.append(frame,label);
      submit.replaceChildren(icon('plus'),n('span',t.addClock));
      submit.onclick=async()=>{
        if(busy||!input.reportValidity())return;
        busy=true; dialog.querySelectorAll('button,input').forEach(e=>e.disabled=true);message.textContent='';
        try {
          const item=await request('/media/clock','POST',{title:t.name,seconds:duration});
          busy=false;finish();onClock(item);
        } catch { message.textContent=t.failed; }
        finally {busy=false;dialog.querySelectorAll('button,input').forEach(e=>e.disabled=false);}
      };
    } else {
      const drop=n('div','','add-file-drop'), picker=n('input');picker.type='file';picker.multiple=true;picker.hidden=true;
      picker.accept='video/mp4,image/jpeg,image/png,image/webp,.mp4,.jpg,.jpeg,.png,.webp';
      const choose=n('button',t.choose,'secondary');choose.type='button';choose.onclick=()=>picker.click();
      const files=values=>{if(!values.length)return;finish();upload(values);};
      picker.onchange=()=>files([...picker.files]);
      drop.ondragover=event=>{event.preventDefault();drop.classList.add('drag-over');};
      drop.ondragleave=()=>drop.classList.remove('drag-over');
      drop.ondrop=event=>{event.preventDefault();event.stopPropagation();files([...event.dataTransfer.files]);};
      drop.append(icon('upload'),n('h3',t.drop),n('p',t.formats),choose,picker);content.append(drop);
      submit.replaceChildren(icon('upload'),n('span',t.choose));submit.onclick=()=>picker.click();
    }
  }
  for(const kind of ['upload','clock']) {
    const button=n('button');button.type='button';button.id='add-tab-'+kind;button.setAttribute('role','tab');button.setAttribute('aria-controls',content.id);button.append(icon(kind),n('span',t[kind]));
    button.onclick=()=>select(kind);buttons[kind]=button;tabs.append(button);
    button.onkeydown=event=>{if(['ArrowLeft','ArrowRight','Home','End'].includes(event.key)){event.preventDefault();const next=event.key==='Home'?'upload':event.key==='End'?'clock':selected==='upload'?'clock':'upload';select(next);buttons[next].focus();}};
  }
  main.append(tabs,content,message);footer.append(cancel,submit);dialog.append(header,main,footer);document.body.append(dialog);select('upload');dialog.showModal();buttons.upload.focus();
}
export function showClockPreview(language) {
  const dialog=n('dialog','','add-content-dialog'), frame=n('iframe','','add-clock-preview');frame.src='/clock/index.html';frame.title=text[language].preview;
  const close=n('button',text[language].close,'secondary');close.onclick=()=>{dialog.close();dialog.remove();};dialog.oncancel=()=>dialog.remove();
  dialog.append(frame,close);document.body.append(dialog);dialog.showModal();
}
