(() => {
  const reduce = matchMedia('(prefers-reduced-motion: reduce)');

  const ease = 'cubic-bezier(.23, 1, .32, 1)';
  const header = document.querySelector('.site-head');
  const sections = [...header.querySelectorAll('.site-nav a')].map(link => ({
    link, section: document.querySelector(link.hash),
  }));
  let queued = false;
  let active;
  function updateSection() {
    queued = false;
    const end = scrollY + innerHeight >= document.documentElement.scrollHeight - 2;
    const headerBottom = Math.max(0, header.getBoundingClientRect().bottom);
    let current;
    if (end) {
      // On tall screens the guide and the download area can both fit below the header.
      const target = sections.find(item => item.link.hash === location.hash);
      current = target && target.section.querySelector('h2').getBoundingClientRect().top >= headerBottom - 2
        ? target : sections.at(-1);
    } else {
      current = sections.filter(item => item.section.getBoundingClientRect().top <= headerBottom + 48).pop();
    }
    if (current === active) return;
    active?.link.removeAttribute('aria-current');
    current?.link.setAttribute('aria-current', 'location');
    active = current;
  }
  function queueSection() {
    if (queued) return;
    queued = true;
    requestAnimationFrame(updateSection);
  }
  window.addEventListener('scroll', queueSection, { passive: true });
  window.addEventListener('resize', queueSection);
  window.addEventListener('pageshow', queueSection);
  window.addEventListener('hashchange', queueSection);
  if ('ResizeObserver' in window) new ResizeObserver(queueSection).observe(document.querySelector('main'));
  updateSection();

  // Reveal newly reached content once. The first viewport and deep links stay still.
  if ('IntersectionObserver' in window && Element.prototype.animate) {
    const observer = new IntersectionObserver(entries => {
      let delay = 0;
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        observer.unobserve(entry.target);
        if (reduce.matches || entry.boundingClientRect.top < innerHeight * .5) continue;
        entry.target.animate([
          { opacity: .68, translate: '0 8px' },
          { opacity: 1, translate: 'none' },
        ], { duration: 240, delay, easing: ease, fill: 'backwards' });
        delay = Math.min(75, delay + 25);
      }
    });
    document.querySelectorAll('[data-rise]').forEach(item => {
      if (item.getBoundingClientRect().top >= innerHeight) observer.observe(item);
    });
  }

  const strip = document.querySelector('.screens');
  const arrows = document.querySelector('.screen-controls');
  const [prev, next] = arrows.querySelectorAll('button');
  function updateStrip() {
    const limit = strip.scrollWidth - strip.clientWidth;
    arrows.hidden = limit <= 1;
    prev.disabled = strip.scrollLeft <= 1;
    next.disabled = strip.scrollLeft >= limit - 1;
  }
  function scrollStrip(step) {
    const [a, b] = strip.children;
    strip.scrollBy({ left: step * (b.offsetLeft - a.offsetLeft), behavior: reduce.matches ? 'instant' : 'smooth' });
  }
  prev.addEventListener('click', () => scrollStrip(-1));
  next.addEventListener('click', () => scrollStrip(1));
  strip.addEventListener('scroll', updateStrip, { passive: true });
  strip.addEventListener('keydown', event => {
    if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
    event.preventDefault();
    scrollStrip(event.key === 'ArrowLeft' ? -1 : 1);
  });
  window.addEventListener('resize', updateStrip);
  updateStrip();

  const viewer = document.querySelector('#viewer');
  if (!viewer.showModal) return; // The image links still open the originals.
  const links = [...document.querySelectorAll('.screens a')];
  const image = viewer.querySelector('.viewer-image');
  const zoom = image.querySelector('button');
  let current = 0;
  let touch;
  let zoomMotion;

  function display(index) {
    const direction = Math.sign(index - current);
    zoomMotion?.cancel();
    current = (index + links.length) % links.length;
    const link = links[current];
    const photo = link.querySelector('img').cloneNode();
    photo.loading = 'eager';
    viewer.querySelector('h2').textContent = link.closest('figure').querySelector('h3 span').textContent;
    viewer.querySelector('.viewer-index').textContent = (current + 1) + ' / ' + links.length;
    zoom.setAttribute('aria-pressed', 'false');
    zoom.replaceChildren(photo);
    image.scrollTop = image.scrollLeft = 0;
    if (viewer.open && photo.animate && !reduce.matches) {
      photo.animate([
        { opacity: .68, translate: direction * 10 + 'px 0' },
        { opacity: 1, translate: 'none' },
      ], { duration: 180, easing: ease });
    }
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
    if (!['ArrowLeft', 'ArrowRight'].includes(event.key) || event.altKey || event.metaKey) return;
    event.preventDefault();
    display(current + (event.key === 'ArrowRight' ? 1 : -1));
  });
  zoom.addEventListener('click', e => {
    const enlarge = zoom.getAttribute('aria-pressed') !== 'true';
    const rect = zoom.getBoundingClientRect();
    const x = e.detail ? (e.clientX - rect.left) / rect.width : 0.5;
    const y = e.detail ? (e.clientY - rect.top) / rect.height : 0.5;
    zoomMotion?.cancel();
    zoom.setAttribute('aria-pressed', String(enlarge));
    image.scrollLeft = x * zoom.offsetWidth - image.clientWidth / 2;
    image.scrollTop = y * zoom.offsetHeight - image.clientHeight / 2;
    if (reduce.matches || !zoom.animate) return;
    const end = zoom.getBoundingClientRect();
    const dx = rect.left - end.left;
    const dy = rect.top - end.top;
    zoomMotion = zoom.animate([
      { transform: 'translate(' + dx + 'px,' + dy + 'px) scale(' + rect.width / end.width + ')' },
      { transform: 'none' },
    ], { duration: 220, easing: ease });
  });
  viewer.addEventListener('close', () => {
    zoomMotion?.cancel();
    touch = null;
  });
  image.addEventListener('touchcancel', () => { touch = null; }, { passive: true });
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
