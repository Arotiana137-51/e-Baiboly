// The worker's /site route, with the public site replaced by a stand-in, and
// the report route's refusals unchanged.
//
//   node --experimental-strip-types cloudflare/issue-report-worker/test-site.mjs
import assert from 'node:assert/strict';
import worker from './src/index.ts';

const asked = [];
globalThis.fetch = async url => {
  asked.push(String(url));
  if (String(url).endsWith('-finday-taloha.apk')) {
    return String(url).includes('/v9.9.9/')
      ? new Response('nope', {status: 404})
      : new Response('APKBYTES', {headers: {'content-type': 'application/octet-stream', 'content-length': '8'}});
  }
  if (String(url).endsWith('/99999999.json')) return new Response('<html>', {status: 404});
  if (String(url).endsWith('/latest.json')) return new Response('', {status: 503});
  return new Response('{"latest":20261204}', {headers: {'content-type': 'text/plain'}});
};
const get = (path, method = 'GET') => worker.fetch(new Request(`https://w.dev${path}`, {method}), {}, {});

const index = await get('/site/patches/bible/index.json');
assert.equal(index.status, 200);
assert.match(index.headers.get('content-type'), /application\/json/);
assert.deepEqual(await index.json(), {latest: 20261204});
assert.equal((await get('/site/patches/hymns/20261204.json')).status, 200);
assert.equal((await get('/site/patches/hymns/99999999.json')).status, 404);
assert.equal((await get('/site/download/latest.json')).status, 502);
assert.deepEqual(asked.slice(0, 2), [
  'https://arotiana137-51.github.io/e-Baiboly/patches/bible/index.json',
  'https://arotiana137-51.github.io/e-Baiboly/patches/hymns/20261204.json',
]);

// Nothing else of the site, and no other site.
const before = asked.length;
for (const path of [
  '/site/', '/site/index.html', '/site/patches/bible/../../../x.json', '/site/patches/other/index.json',
  '/site/patches/bible/1.json', '/site//evil.example/latest.json', '/site/download/latest.json/x',
]) {
  assert.equal((await get(path)).status, 404, path);
}
assert.equal((await get('/site/patches/bible/index.json', 'POST')).status, 404);
assert.equal(asked.length, before);

// The APK for old phones, from GitHub Releases: that file name only, GET only.
const apk = await get('/apk/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk');
assert.equal(apk.status, 200);
assert.equal(apk.headers.get('content-type'), 'application/vnd.android.package-archive');
assert.equal(await apk.text(), 'APKBYTES');
assert.equal(asked.at(-1), 'https://github.com/arotiana137-51/e-Baiboly/releases/download/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk');
assert.equal((await get('/apk/v9.9.9/e-Baiboly-9.9.9-finday-taloha.apk')).status, 404);
const beforeApk = asked.length;
for (const path of [
  '/apk/v1.4.6/e-Baiboly-1.4.5-finday-taloha.apk', '/apk/v1.4.6/e-Baiboly-1.4.6-universel.apk',
  '/apk/1.4.6/e-Baiboly-1.4.6-finday-taloha.apk', '/apk/v1.4.6/../../x.apk',
  '/apk/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk/x',
]) {
  assert.equal((await get(path)).status, 404, path);
}
assert.equal((await get('/apk/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk', 'POST')).status, 404);
assert.equal(asked.length, beforeApk);

assert.equal((await get('/report')).status, 405);
assert.equal((await get('/report', 'POST')).status, 500); // no APPS_SCRIPT_WEBAPP_URL here
console.log('worker /site and /apk: ok');
