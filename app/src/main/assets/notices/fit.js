(() => {
  const content = document.querySelector('.notice-languages');
  function fit() {
    let scale = 1;
    content.style.setProperty('--fit', scale);
    while (Array.from(content.children).some(section => section.scrollHeight > content.clientHeight + 1) && scale > .35) {
      scale -= .025;
      content.style.setProperty('--fit', scale.toFixed(3));
    }
  }
  window.addEventListener('resize', fit);
  document.fonts.ready.then(fit);
  fit();
})();
