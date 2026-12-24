import assert from 'node:assert/strict';
import worker from '../web/download-worker.mjs';
const path = '/downloads/Morrow-3.2.2.apk';
const host = 'https://morrow.xvyan.cn';
let count = 0;
const tasks = [];
const ctx = { waitUntil: task => tasks.push(task) };
const db = {
  prepare: () => ({
    bind: version => ({ run() { assert.equal(version, '3.2.2'); ++count; } }),
    all: () => ({ results: [{ version: '3.2.2', requests: count }] })
  })
};
async function test(headers = {}, method = 'GET', status = 200, source = host, store = db) {
  const asset = new Response(null, { status });
  const res = await worker.fetch(new Request(source + path, { headers, method }),
    { DOWNLOADS: store, ASSETS: { fetch: req => {
      if (req.url.includes('/packages/')) {
        assert.equal(req.method, 'HEAD');
        return new Response(null, { status: status === 206 ? 200 : status });
      }
      return asset;
    } } }, ctx);
  const redirect = source !== 'https://preview.pages.dev' && method === 'GET' && status !== 404
    && (!headers.Range || headers.Range === 'bytes=0-') && !headers['Sec-Purpose'];
  assert.equal(res.status, redirect ? 307 : status);
  if (redirect) {
    assert.equal(res.headers.get('Location'), source + '/packages/Morrow-3.2.2.apk');
    assert.equal(res.headers.get('Cache-Control'), 'no-store');
  } else {
    if (source !== host) assert.equal(res, asset);
    assert.equal(res.status, asset.status);
    if (source === host) assert.equal(res.headers.get('Cache-Control'), 'private, no-cache');
  }
  await Promise.all(tasks);
}
await test();
await test({Range:'bytes=0-'}, 'GET', 206);
await test({Range:'bytes=0-65535'}, 'GET', 206);
await test({Range:'bytes=0-65535'});
await test({Range:'bytes=65536-'}, 'GET', 206);
await test({}, 'HEAD');
await test({}, 'GET', 404);
await test({}, 'GET', 200, 'https://preview.pages.dev');
await test({'Sec-Purpose':'prefetch'});
await test({}, 'GET', 200, host, null);
assert.equal(count, 2);
const res = await worker.fetch(new Request(host + '/api/downloads'), {DOWNLOADS:db}, ctx);
assert.equal((await res.json()).total, 2);
assert.equal(res.headers.get('cache-control'), 'no-store');

const fallback = new Response('original');
const result = await worker.fetch(new Request(host + path), {
  DOWNLOADS: db,
  ASSETS: { fetch: req => req.method === 'HEAD'
    ? new Response(null, { headers: { 'Content-Type': 'text/html' } }) : fallback }
}, ctx);
assert.equal(await result.text(), 'original');
await Promise.all(tasks);
assert.equal(count, 2);
const routes = JSON.parse((await import('node:fs')).readFileSync('web/download-routes.json'));
assert.deepEqual(routes.include, ['/downloads/*', '/api/downloads']);
console.log('Download worker checks passed');

await test({}, 'GET', 200, 'https://xv-morrow-trial-9c6d.pages.dev');
assert.equal(count, 3);
