(() => {
  const feedback = document.querySelector('.download-feedback');
  const status = document.querySelector('[data-download-status]');
  const frame = document.querySelector('[data-download-frame]');

  feedback.querySelector('button').addEventListener('click', () => {
    feedback.hidden = true;
  });

  const mirror = document.querySelector('[data-mirror-download]');
  if (mirror) {
    // Warm the static package only near the download section. HEAD never
    // transfers the APK body or visits the counted entry point.
    if (typeof IntersectionObserver !== 'undefined'
        && location.hostname === 'morrow.xvyan.cn' && !navigator.connection?.saveData) {
      const observer = new IntersectionObserver(entries => {
        if (!entries.some(entry => entry.isIntersecting)) return;
        observer.disconnect();
        const path = new URL(mirror.href).pathname;
        if (/^\/downloads\/Morrow-[0-9.]+\.apk$/.test(path)) {
          fetch(path.replace('/downloads/', '/packages/'), { method: 'HEAD' }).catch(() => {});
        }
      }, { rootMargin: '320px' });
      observer.observe(mirror);
    }
    let pending = false;
    mirror.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button > 0) return;
      feedback.hidden = false;
      if (pending) {
        event.preventDefault();
        return;
      }
      // Keep the native download and its user gesture intact.
      pending = true;
      status.textContent = '正在请求下载，请稍候…';
      setTimeout(() => {
        pending = false;
        status.textContent = '若浏览器没有下载提示，请重试或使用备用下载。';
      }, 3000);
    });
  }

  document.querySelectorAll('[data-download]').forEach(button => {
    button.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button > 0) return;
      event.preventDefault();
      const url = new URL(button.href);
      if (url.protocol !== 'https:' || url.hostname !== 'github.com' || url.port
          || url.username || url.password || url.search || url.hash
          || !url.pathname.startsWith('/fangfar/Morrow/releases/download/')
          || !url.pathname.endsWith('.apk')) {
        feedback.hidden = false;
        status.textContent = '下载地址暂不可用，请手动下载。';
        return;
      }
      feedback.hidden = false;
      status.textContent = '已请求下载，请查看浏览器下载提示。若未开始，可手动下载。';
      frame.src = url.href;
    });
  });
})();
