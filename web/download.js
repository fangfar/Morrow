(() => {
  const feedback = document.querySelector('.download-feedback');
  const status = document.querySelector('[data-download-status]');
  const frame = document.querySelector('[data-download-frame]');

  feedback.querySelector('button').addEventListener('click', () => {
    feedback.hidden = true;
  });

  async function probe(origin, path, digest, signal) {
    const response = await fetch(origin + path.replace('/downloads/', '/packages/'), {
      headers: { Range: 'bytes=0-65535' }, signal, credentials: 'omit',
      cache: 'no-store', redirect: 'error', referrerPolicy: 'no-referrer',
    });
    if (![200, 206].includes(response.status)) throw new Error('Unavailable package');
    // Some edges ignore Range. Stop reading after the first 64 KiB.
    const reader = response.body.getReader();
    const bytes = new Uint8Array(65536);
    try {
      let offset = 0;
      while (offset < bytes.length) {
        const { value, done } = await reader.read();
        if (done) throw new Error('Short package');
        const part = value.subarray(0, bytes.length - offset);
        bytes.set(part, offset);
        offset += part.length;
      }
    } finally {
      reader.cancel().catch(() => {});
    }
    const hash = new Uint8Array(await crypto.subtle.digest('SHA-256', bytes));
    if (Array.from(hash, b => b.toString(16).padStart(2, '0')).join('') !== digest) {
      throw new Error('Unexpected package');
    }
    return origin + path;
  }

  async function choose(path, digest) {
    const controller = new AbortController();
    let timer;
    try {
      const routes = ['https://morrow.xvyan.cn', 'https://xv-morrow-trial-9c6d.pages.dev'];
      return await Promise.race([
        Promise.any(routes.map(origin => probe(origin, path, digest, controller.signal))),
        new Promise(resolve => { timer = setTimeout(() => resolve(path), 3000); }),
      ]);
    } catch {
      return path;
    } finally {
      clearTimeout(timer);
      controller.abort();
    }
  }

  const mirror = document.querySelector('[data-mirror-download]');
  if (mirror) {
    let pending = false;
    mirror.addEventListener('click', async event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button > 0) return;
      if (pending) {
        event.preventDefault();
        return;
      }
      const path = new URL(mirror.href).pathname;
      if (location.hostname !== 'morrow.xvyan.cn' || !/^\/downloads\/Morrow-[0-9.]+\.apk$/.test(path)
          || !mirror.dataset.prefix || !Promise.any || !window.AbortController || !window.crypto?.subtle
          || navigator.connection?.saveData) return;
      event.preventDefault();
      pending = true;
      feedback.hidden = false;
      status.textContent = '正在请求下载，请稍候…';
      const target = await choose(path, mirror.dataset.prefix);
      frame.src = target;
      status.textContent = '已请求下载，若浏览器没有提示，请使用备用下载。';
      setTimeout(() => { pending = false; }, 3000);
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
