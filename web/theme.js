(() => {
  const root = document.documentElement;
  let preference;
  try { preference = localStorage.getItem('site-theme'); } catch (_) {}
  // Carry an explicit choice across the project links without sending a cookie.
  const incoming = /^#xv-theme=(dark|light)$/.exec(window.location.hash);
  if (incoming) {
    preference = incoming[1];
    try { sessionStorage.setItem('xv-theme', preference); } catch {}
    history.replaceState(history.state, '', location.pathname + location.search);
  } else {
    try { preference = sessionStorage.getItem('xv-theme') || preference; } catch {}
  }
  const system = window.matchMedia('(prefers-color-scheme: dark)');
  root.dataset.theme = preference === 'dark' || (preference !== 'light' && system.matches) ? 'dark' : 'light';
  function sync() {
    for (const link of document.querySelectorAll('[data-theme-link]')) {
      link.hash = ['dark', 'light'].includes(preference) ? 'xv-theme=' + preference : '';
    }
    const button = document.querySelector('.theme-toggle');
    const dark = root.dataset.theme === 'dark';
    if (button) {
      button.setAttribute('aria-pressed', String(dark));
      button.title = dark ? '切换为浅色模式' : '切换为深色模式';
      button.setAttribute('aria-label', button.title);
    }
    document.querySelector('meta[name="theme-color"]').content = dark ? '#201F1C' : '#FAF6EF';
  }
  document.addEventListener('DOMContentLoaded', () => {
    sync();
    document.querySelector('.theme-toggle').addEventListener('click', () => {
      root.dataset.theme = root.dataset.theme === 'dark' ? 'light' : 'dark';
      preference = root.dataset.theme;
      try { sessionStorage.removeItem('xv-theme'); } catch {}
      try { localStorage.setItem('site-theme', preference); } catch (_) {}
      sync();
    });
  });
  window.addEventListener('storage', event => {
    if (event.key !== 'site-theme' && event.key !== null) return;
    preference = event.newValue;
    try { sessionStorage.removeItem('xv-theme'); } catch {}
    root.dataset.theme = preference === 'dark' || (preference !== 'light' && system.matches) ? 'dark' : 'light';
    sync();
  });
  system.addEventListener('change', () => {
    if (preference === 'dark' || preference === 'light') return;
    root.dataset.theme = system.matches ? 'dark' : 'light';
    sync();
  });
})();
