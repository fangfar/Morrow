const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const source = fs.readFileSync('web/download.js', 'utf8');
const apk = 'https://github.com/fangfar/Morrow/releases/download/v3.1.1/Morrow-3.1.1.apk';
const button = { href: apk, addEventListener: (_, fn) => { button.click = fn; } };
const close = { addEventListener: (_, fn) => { close.click = fn; } };
const feedback = { hidden: true, querySelector: () => close };
const status = {};
const frame = {};
vm.runInNewContext(source, {
  document: {
    querySelectorAll: () => [button],
    querySelector: selector => ({ '.download-feedback': feedback, '[data-download-status]': status, '[data-download-frame]': frame })[selector],
  },
  URL,
});
const click = () => ({ button: 0, preventDefault() { this.prevented = true; } });
const normal = click();
button.click(normal);
assert.equal(normal.prevented, true);
assert.equal(frame.src, apk);
assert.equal(feedback.hidden, false);
assert.match(status.textContent, /手动下载/);
close.click();
assert.equal(feedback.hidden, true);
const modified = { ...click(), ctrlKey: true };
button.click(modified);
assert.equal(modified.prevented, undefined);
button.href = 'https://example.com/app.apk';
const invalid = click();
button.click(invalid);
assert.equal(invalid.prevented, true);
assert.equal(frame.src, apk);
const { webcrypto, createHash } = require('node:crypto');
const bytes = new Uint8Array(65536).fill(42);
const path = '/downloads/Morrow-3.2.2.apk';
const site = 'https://morrow.xvyan.cn';
const backup = 'https://xv-morrow-trial-9c6d.pages.dev';
async function race(primary, alternate, expected, saveData = false) {
  const mirror = { href: site + path, dataset: { prefix: createHash('sha256').update(bytes).digest('hex') },
    addEventListener: (_, fn) => { mirror.click = fn; } };
  const downloads = [];
  const signals = [];
  const context = {
    document: {
      querySelectorAll: () => [],
      querySelector: selector => ({ '.download-feedback': feedback, '[data-download-status]': status,
        '[data-download-frame]': {set src(value) { downloads.push(value); }},
        '[data-mirror-download]': mirror })[selector],
    },
    URL, navigator: {connection: {saveData}}, location: {hostname: 'morrow.xvyan.cn'},
    window: {AbortController, crypto: webcrypto}, crypto: webcrypto, AbortController,
    fetch: async (url, options) => {
      signals.push(options.signal);
      assert.equal(options.headers.Range, 'bytes=0-65535');
      assert.equal(new URL(url).pathname, '/packages/Morrow-3.2.2.apk');
      const mode = url.startsWith(site) ? primary : alternate;
      if (mode === 'hang') return new Promise(() => {});
      if (mode === 'fail') throw new Error('offline');
      if (mode === 'slow') await new Promise(resolve => setTimeout(resolve, 30));
      return new Response(mode === 'bad' ? new Uint8Array(65536) :
        mode === 'short' ? bytes.slice(0, 42) : bytes, {status: 206});
    },
    clearTimeout, setTimeout: fn => setTimeout(fn, 100),
  };
  vm.runInNewContext(source, context);
  const first = click();
  const pending = mirror.click(first);
  if (saveData) {
    assert.equal(first.prevented, undefined);
    assert.equal(signals.length, 0);
    return;
  }
  assert.equal(first.prevented, true);
  const again = click();
  await mirror.click(again);
  assert.equal(again.prevented, true);
  await pending;
  assert.deepEqual(downloads, [expected + path]);
  assert.equal(signals.length, 2);
  assert.ok(signals.every(signal => signal.aborted));
}
(async () => {
  await race('slow', 'good', backup);
  await race('good', 'slow', site);
  await race('bad', 'slow', backup);
  await race('short', 'fail', '');
  await race('hang', 'hang', '');
  await race('good', 'good', '', true);
  console.log('Website download checks passed');
})().catch(error => { console.error(error); process.exitCode = 1; });
require('./WebsiteThemeChecks.cjs');
require('./WebsiteDisclosureChecks.cjs');
