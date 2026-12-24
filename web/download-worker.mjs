export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    if (url.pathname === '/api/downloads') {
      const headers = { 'Cache-Control': 'no-store', 'X-Robots-Tag': 'noindex' };
      if (request.method !== 'GET') return new Response(null, { status: 405, headers });
      try {
        const { results } = await env.DOWNLOADS.prepare(
          'SELECT version, requests FROM downloads ORDER BY version'
        ).all();
        const total = results.reduce((n, row) => n + row.requests, 0);
        return Response.json({ total, versions: results }, { headers });
      } catch {
        return new Response(null, { status: 503, headers });
      }
    }

    const match = /^\/downloads\/Morrow-(\d+(?:\.\d+)+)\.apk$/.exec(url.pathname);
    const range = request.headers.get('Range');
    if (!match || !['morrow.xvyan.cn', 'xv-morrow-trial-9c6d.pages.dev'].includes(url.hostname)) return env.ASSETS.fetch(request);
    const start = request.method === 'GET'
        && (!range || range === 'bytes=0-')
        && !/prefetch/i.test(request.headers.get('Sec-Purpose') || request.headers.get('Purpose') || '');
    // Leave probes and resumed transfers on the original URL. Only new
    // downloads need a counted redirect to the cacheable static package.
    if (start) {
      const target = new URL('/packages/' + match[0].split('/').pop(), url);
      const asset = await env.ASSETS.fetch(new Request(target, { method: 'HEAD' }));
      if (asset.status === 200 && !/text\/html/i.test(asset.headers.get('Content-Type') || '')) {
        ctx.waitUntil(increment(env.DOWNLOADS, match[1]));
        return new Response(null, { status: 307, headers: {
          Location: target.href, 'Cache-Control': 'no-store'
        } });
      }
    }
    const response = await env.ASSETS.fetch(request);
    // Keep Pages asset caching behind the worker. A shared cache in front
    // would serve subsequent APK requests without running the counter.
    const download = new Response(response.body, response);
    download.headers.set('Cloudflare-CDN-Cache-Control', 'no-store');
    download.headers.set('Cache-Control', 'private, no-cache');
    return download;
  }
};

async function increment(db, version) {
  try {
    await db.prepare('INSERT INTO downloads(version, requests) VALUES (?, 1) ON CONFLICT(version) DO UPDATE SET requests = requests + 1')
      .bind(version).run();
  } catch {
    console.error('Download counter unavailable');
  }
}
