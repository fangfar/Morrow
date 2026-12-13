(() => {
  const film = document.querySelector('#film');
  const video = film.querySelector('video');
  const cover = film.querySelector('.film-cover');
  const replay = film.querySelector('.film-replay');
  const source = cover.querySelector('source');
  const phone = matchMedia(source.media);
  const [wide, tall] = film.querySelectorAll('[data-poster]');
  const download = film.querySelector('[download]');
  const error = film.querySelector('[role="status"]');
  const screen = film.querySelector('.film-screen');
  const reduce = matchMedia('(prefers-reduced-motion: reduce)');
  let resizing;
  let chosen = false;
  let resumeAt = 0;

  function showPoster(show) {
    cover.hidden = !show;
    video.hidden = show;
    video.controls = true;
    replay.hidden = true;
  }

  function start() {
    // Some browsers request media despite preload="none". Only bind the file on intent.
    error.hidden = true;
    if (video.src !== cover.href || video.error) video.src = cover.href;
    showPoster(false);
    video.play().catch(reason => {
      if (reason.name === 'NotAllowedError') showPoster(true);
    });
  }

  function select(link) {
    const playing = !video.paused && !video.error;
    const animate = chosen && screen.animate && !reduce.matches;
    const before = animate && screen.getBoundingClientRect();
    resizing?.cancel();
    // Keep the target time even if a second switch interrupts the first load.
    if (video.readyState) resumeAt = video.ended ? 0 : video.currentTime;
    film.dataset.view = link === tall ? 'portrait' : 'landscape';
    for (const item of [wide, tall]) {
      if (item === link) item.setAttribute('aria-current', 'true');
      else item.removeAttribute('aria-current');
    }
    cover.href = download.href = link.href;
    download.setAttribute('aria-label', '下载' + link.textContent.trim() + '视频');
    error.hidden = true;
    if (playing) start();
    else if (resumeAt) {
      video.preload = 'auto';
      video.src = link.href;
      showPoster(false);
    } else showPoster(true);

    if (animate) {
      // The toolbar stays in place. Media retains its own aspect ratio during a switch.
      const after = screen.getBoundingClientRect();
      resizing = screen.animate([
        { width: before.width + 'px', height: before.height + 'px', opacity: .75 },
        { width: after.width + 'px', height: after.height + 'px', opacity: 1 },
      ], { duration: 240, easing: 'cubic-bezier(.23, 1, .32, 1)' });
    }
  }

  function fitPlayer() {
    const rect = film.getBoundingClientRect();
    if (rect.top < document.querySelector('.site-head').offsetHeight || rect.bottom > innerHeight) {
      film.scrollIntoView({ block: 'center' });
    }
  }

  for (const link of [wide, tall, cover]) {
    link.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
      event.preventDefault();
      chosen = true;
      const target = link.href === tall.href ? tall : wide;
      source.media = target === tall ? 'all' : 'not all';
      video.poster = target.dataset.poster;
      if (link === cover) {
        start();
        video.focus({ preventScroll: true });
        fitPlayer();
      } else if (link.href !== cover.href || video.error) {
        select(link);
      }
    });
  }
  // Leave the closing app icon visible once inline playback ends.
  video.addEventListener('ended', () => {
    if (document.fullscreenElement || video.webkitDisplayingFullscreen || document.pictureInPictureElement === video) return;
    const focused = document.activeElement === video;
    video.controls = false;
    replay.hidden = false;
    if (focused) replay.focus({ preventScroll: true });
  });
  replay.addEventListener('click', () => {
    start();
    video.focus({ preventScroll: true });
  });
  video.addEventListener('play', () => showPoster(false));
  video.addEventListener('loadedmetadata', () => {
    if (resumeAt) video.currentTime = resumeAt;
    resumeAt = 0;
  });
  video.addEventListener('error', () => {
    showPoster(true);
    error.hidden = false;
  });
  function chooseDefault() {
    if (!chosen) select(phone.matches ? tall : wide);
  }
  chooseDefault();
  phone.addEventListener('change', chooseDefault);
})();
