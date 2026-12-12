(() => {
  const reduce = matchMedia('(prefers-reduced-motion: reduce)');

  // Animate once, leaving content visible if JavaScript or animation is unavailable.
  if ('IntersectionObserver' in window && Element.prototype.animate) {
    const observer = new IntersectionObserver(entries => {
      let delay = 0;
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        observer.unobserve(entry.target);
        if (entry.boundingClientRect.top < innerHeight * 0.25) continue;
        if (reduce.matches) {
          entry.target.animate({ opacity: [0.65, 1] }, 140);
        } else {
          entry.target.animate([
            { opacity: 0, transform: 'translateY(26px)', easing: 'cubic-bezier(.2,.7,.22,1)' },
            { opacity: 1, transform: 'translateY(-2px)', offset: 0.7, easing: 'ease-in-out' },
            { opacity: 1, transform: 'translateY(0)' },
          ], { duration: 580, delay, fill: 'backwards' });
          delay = Math.min(150, delay + 50);
        }
      }
    });
    document.querySelectorAll('[data-rise]').forEach(item => observer.observe(item));
  }

  const viewer = document.querySelector('#viewer');
  if (!viewer.showModal) return; // The image links still open the originals.
  const links = [...document.querySelectorAll('.screens a')];
  const image = viewer.querySelector('.viewer-image');
  const zoom = image.querySelector('button');
  let current = 0;
  let touch;

  function display(index) {
    current = (index + links.length) % links.length;
    const link = links[current];
    const photo = link.querySelector('img').cloneNode();
    photo.loading = 'eager';
    viewer.querySelector('h2').textContent = link.closest('figure').querySelector('h3 span').textContent;
    viewer.querySelector('.viewer-index').textContent = (current + 1) + ' / ' + links.length;
    zoom.setAttribute('aria-pressed', 'false');
    zoom.replaceChildren(photo);
    image.scrollTop = image.scrollLeft = 0;
    if (viewer.open && photo.animate) photo.animate({ opacity: [0.45, 1] }, 180);
  }

  links.forEach((link, index) => {
    link.setAttribute('aria-haspopup', 'dialog');
    link.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
      event.preventDefault();
      display(index);
      viewer.showModal();
    });
  });
  viewer.addEventListener('click', event => {
    if (event.target === viewer || event.target === image) viewer.close();
  });
  viewer.querySelectorAll('[data-step]').forEach(button => {
    button.addEventListener('click', () => display(current + Number(button.dataset.step)));
  });
  viewer.addEventListener('keydown', event => {
    if (event.key === 'ArrowRight') display(current + 1);
    if (event.key === 'ArrowLeft') display(current - 1);
  });
  zoom.addEventListener('click', e => {
    const enlarge = zoom.getAttribute('aria-pressed') !== 'true';
    const rect = zoom.getBoundingClientRect();
    const x = e.detail ? (e.clientX - rect.left) / rect.width : 0.5;
    const y = e.detail ? (e.clientY - rect.top) / rect.height : 0.5;
    zoom.setAttribute('aria-pressed', String(enlarge));
    image.scrollLeft = x * zoom.offsetWidth - image.clientWidth / 2;
    image.scrollTop = y * zoom.offsetHeight - image.clientHeight / 2;
  });
  image.addEventListener('touchstart', event => {
    touch = event.touches.length === 1 && zoom.getAttribute('aria-pressed') === 'false'
      ? event.touches[0] : null;
  }, { passive: true });
  image.addEventListener('touchend', event => {
    if (!touch) return;
    const dx = event.changedTouches[0].clientX - touch.clientX;
    const dy = event.changedTouches[0].clientY - touch.clientY;
    if (Math.abs(dx) > 45 && Math.abs(dx) > 1.5 * Math.abs(dy)) display(current + (dx < 0 ? 1 : -1));
    touch = null;
  }, { passive: true });
})();
