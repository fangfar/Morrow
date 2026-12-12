(() => {
  const dialog = document.querySelector('#film');
  const trigger = document.querySelector('.watch-film');
  if (!dialog.showModal) return; // The trigger also works as a direct MP4 link.

  const video = dialog.querySelector('video');
  const playButton = dialog.querySelector('.film-screen button');
  const [wide, tall] = dialog.querySelectorAll('[data-poster]');
  const download = dialog.querySelector('[download]');
  const error = dialog.querySelector('[role="status"]');
  let pushed = false;

  function showPoster(show) {
    playButton.hidden = !show;
    video.controls = !show;
  }

  function start() {
    showPoster(false);
    video.play().catch(reason => {
      if (reason.name === 'NotAllowedError') showPoster(true);
    });
  }

  function select(link, play) {
    const time = video.ended ? 0 : video.currentTime;
    dialog.classList.toggle('portrait', link === tall);
    for (const item of [wide, tall]) {
      if (item === link) item.setAttribute('aria-current', 'true');
      else item.removeAttribute('aria-current');
    }
    download.href = link.href;
    download.setAttribute('aria-label', '下载' + link.textContent + '视频');
    video.poster = link.dataset.poster;
    error.hidden = true;
    video.preload = time ? 'auto' : 'none';
    video.src = link.href;
    if (time) video.currentTime = time;
    if (play) start();
    else showPoster(!time);
  }

  function open(play) {
    dialog.showModal();
    select(window.matchMedia('(orientation: portrait)').matches ? tall : wide, play);
  }

  function plainClick(event) {
    return !event.ctrlKey && !event.metaKey && !event.shiftKey && !event.altKey && event.button === 0;
  }

  trigger.addEventListener('click', event => {
    if (!plainClick(event)) return;
    event.preventDefault();
    history.pushState(null, '', '#film');
    pushed = true;
    open(true);
  });
  for (const link of [wide, tall]) {
    link.addEventListener('click', event => {
      if (!plainClick(event)) return;
      event.preventDefault();
      if (video.error || link.href !== video.src) select(link, !video.paused);
    });
  }
  playButton.addEventListener('click', () => {
    start();
    video.focus();
  });
  video.addEventListener('error', () => {
    showPoster(false);
    error.hidden = false;
  });
  dialog.addEventListener('click', event => {
    if (event.target === dialog) dialog.close();
  });
  dialog.addEventListener('close', () => {
    video.pause();
    video.removeAttribute('src');
    video.load();
    if (location.hash === '#film') {
      if (pushed) history.back();
      else history.replaceState(history.state, '', location.pathname + location.search);
    }
    pushed = false;
  });

  function syncHash() {
    if (location.hash === '#film' && !dialog.open) open(false);
    else if (location.hash !== '#film' && dialog.open) dialog.close();
  }
  window.addEventListener('hashchange', syncHash);
  syncHash();
})();
