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
let warm;
const mirror = { href: 'https://morrow.xvyan.cn/downloads/Morrow-3.2.2.apk', addEventListener: (_, fn) => { mirror.click = fn; } };
let finish;
vm.runInNewContext(source, {
  document: {
    querySelectorAll: () => [],
    querySelector: selector => ({ '.download-feedback': feedback, '[data-download-status]': status,
      '[data-mirror-download]': mirror })[selector],
  },
  URL, navigator: {}, location: {hostname: 'morrow.xvyan.cn'},
  IntersectionObserver: class {
    constructor(callback) { this.callback = callback; }
    observe() { this.callback([{isIntersecting: true}]); }
    disconnect() {}
  },
  fetch: async (path, options) => { warm = [path, options.method]; },
  setTimeout: (fn, delay) => { assert.equal(delay, 3000); finish = fn; },
});
feedback.hidden = true;
assert.deepEqual(warm, ['/packages/Morrow-3.2.2.apk', 'HEAD']);
const first = click();
mirror.click(first);
assert.equal(first.prevented, undefined);
assert.equal(feedback.hidden, false);
assert.match(status.textContent, /正在请求/);
const second = click();
mirror.click(second);
assert.equal(second.prevented, true);
finish();
assert.match(status.textContent, /备用下载/);
const retry = click();
mirror.click(retry);
assert.equal(retry.prevented, undefined);
console.log('Website download checks passed');
require('./WebsiteThemeChecks.cjs');
require('./WebsiteDisclosureChecks.cjs');
