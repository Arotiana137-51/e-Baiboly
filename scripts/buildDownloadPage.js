#!/usr/bin/env node
/**
 * Writes the official site's download page and the file the app reads to
 * learn about updates, both served by GitHub Pages from docs/download/:
 *
 *   docs/download/index.html   the page, Malagasy first, then French
 *   docs/download/latest.json  {versionCode, versionName, page, apks[], ancien}
 *
 *   yarn build:download-page
 *
 * The APK list comes from dist/site/SHA256SUMS.txt (written by
 * `yarn build:direct`). Without it the page says the site APKs are coming
 * and latest.json lists none: never link a file that isn't published.
 * Run it after the GitHub Release for this version exists (lot 4 automates
 * both). Set SIGNING_CERT_SHA256 to show the signing certificate fingerprint.
 *
 * The page must open on the oldest phone browsers (Android 2.x): plain HTML
 * that works with JS off, CSS without variables or flexbox, ES3 script.
 */

const fs = require('fs');
const path = require('path');
const {ABI_LABELS, ancienApkName} = require('./buildDirectApks');

const REPO_ROOT = path.resolve(__dirname, '..');
const OUT_DIR = path.join(REPO_ROOT, 'docs/download');
const SUMS_PATH = path.join(REPO_ROOT, 'dist/site/SHA256SUMS.txt');
const REPO_URL = 'https://github.com/arotiana137-51/e-Baiboly';
const PAGE_URL = 'https://arotiana137-51.github.io/e-Baiboly/download/';

// Which phones each APK is for, shown next to its link.
const ABI_HINTS = {
  'armeabi-v7a': 'ARM 32 bits (finday taloha / anciens téléphones)',
  'arm64-v8a': 'ARM 64 bits (finday maro ankehitriny / la plupart des téléphones récents)',
  x86: 'Intel 32 bits',
  x86_64: 'Intel 64 bits (Chromebook)',
  universal: 'Ho an\'ny finday rehetra, lehibe kokoa / pour tous, plus gros',
};

const versionCodeFromGradle = gradle => {
  const match = /^\s*versionCode\s+(\d+)\s*$/m.exec(gradle);
  if (!match) throw new Error('No versionCode in android/app/build.gradle');
  return Number(match[1]);
};

/** SHA256SUMS.txt lines -> [{abi, name, sha256}], in ABI_LABELS order. */
const parseSums = (text, version) => {
  const byName = {};
  text.split('\n').forEach(line => {
    const m = /^([0-9a-f]{64}) {2}(\S+)$/.exec(line.trim());
    if (m) byName[m[2]] = m[1];
  });
  return Object.keys(ABI_LABELS)
    .map(abi => {
      const name = `e-Baiboly-${version}-${ABI_LABELS[abi]}.apk`;
      return byName[name] ? {abi, name, sha256: byName[name]} : null;
    })
    .filter(Boolean);
};

/** The old phones' APK of this version in SHA256SUMS.txt, or null: then the page says it's coming. */
const parseAncien = (text, version) => {
  const name = ancienApkName(version);
  const line = text
    .split('\n')
    .map(l => /^([0-9a-f]{64}) {2}(\S+)$/.exec(l.trim()))
    .find(m => m && m[2] === name);
  return line ? {name, sha256: line[1]} : null;
};

const apkUrl = (version, name) => `${REPO_URL}/releases/download/v${version}/${name}`;

// With no APK published, versionCode is null so the app offers nothing:
// an update prompt must never lead to a page with nothing to download.
// The app for old phones reads ancien.versionCode (Updates.java); null offers nothing.
const buildLatest = ({version, versionCode, apks, ancien = null}) => ({
  versionCode: apks.length ? versionCode : null,
  versionName: version,
  page: PAGE_URL,
  minAndroid: '7.0',
  apks: apks.map(a => ({abi: a.abi, url: apkUrl(version, a.name), sha256: a.sha256})),
  ancien: ancien
    ? {versionCode, versionName: version, minAndroid: '1.6', url: apkUrl(version, ancien.name), sha256: ancien.sha256}
    : null,
});

const escapeHtml = s =>
  String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

const renderPage = ({version, apks, ancien = null, certSha256}) => {
  const rows = apks
    .map(
      a => `      <tr id="apk-${escapeHtml(a.abi)}">
        <td><a href="${escapeHtml(apkUrl(version, a.name))}">${escapeHtml(a.name)}</a></td>
        <td>${escapeHtml(ABI_HINTS[a.abi])}</td>
        <td class="hash">${escapeHtml(a.sha256)}</td>
      </tr>`,
    )
    .join('\n');

  const modern = apks.length
    ? `  <p id="pick" class="pick">Tsy fantatrao izay hakana? Raiso ilay <a href="${escapeHtml(
        apkUrl(version, apks.find(a => a.abi === 'universal').name),
      )}">universel</a>.<br><small>Vous ne savez pas lequel prendre ? Prenez l'universel.</small></p>
  <table>
    <thead><tr><th>Rakitra / Fichier</th><th>Finday / Téléphone</th><th>SHA-256</th></tr></thead>
    <tbody>
${rows}
    </tbody>
  </table>`
    : `  <p class="soon">Ho avy tsy ho ela. Mandritra izany, ampiasao ny <a href="https://play.google.com/store/apps/details?id=com.ebaiboly.app">Google Play</a>.<br>
    <small>Bientôt disponible. En attendant, utilisez Google Play.</small></p>`;

  // Malagasy wording to be checked by the owner.
  const old = ancien
    ? `  <p>Version ${escapeHtml(version)} ho an'ireo finday ireo.<br><small>Version ${escapeHtml(version)} pour ces téléphones.</small></p>
  <table>
    <thead><tr><th>Rakitra / Fichier</th><th>Finday / Téléphone</th><th>SHA-256</th></tr></thead>
    <tbody>
      <tr id="apk-ancien">
        <td><a href="${escapeHtml(apkUrl(version, ancien.name))}">${escapeHtml(ancien.name)}</a></td>
        <td>Android 1.6 – 6.0</td>
        <td class="hash">${escapeHtml(ancien.sha256)}</td>
      </tr>
    </tbody>
  </table>
  <p class="note">Rindrankajy misaraka io: tsy manolo ny e-Baiboly avy amin'ny Google Play izy, ary tsy soloin'io koa.<br>
    <small>C'est une application à part : elle ne remplace pas celle de Google Play, et celle-ci ne la remplace pas.</small></p>`
    : `  <p class="soon">Eo am-panamboarana ny e-Baiboly ho an'ireo finday ireo, miaraka amin'ny fahafahana rehetra. Ho avy tsy ho ela.<br>
    <small>L'application pour ces téléphones, avec toutes les fonctions, est en préparation.</small></p>`;

  const cert = certSha256
    ? `  <p>Sonia nanaovana azy / Empreinte du certificat de signature (SHA-256) :<br><span class="hash">${escapeHtml(
        certSha256,
      )}</span></p>\n`
    : '';

  return `<!DOCTYPE html>
<html lang="mg">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Haka ny e-Baiboly / Télécharger e-Baiboly</title>
  <meta name="description" content="Alaivo maimaimpoana ny e-Baiboly ho an'ny finday Android rehetra. Téléchargez e-Baiboly pour tous les téléphones Android.">
  <style>
    body { margin: 0 auto; padding: 24px 12px; max-width: 680px; font-family: sans-serif; font-size: 17px; line-height: 1.5; color: #222; background: #fff; }
    h1 { font-size: 28px; margin: 0 0 4px; }
    h2 { font-size: 20px; margin-top: 32px; border-bottom: 1px solid #ddd; }
    small { color: #555; }
    table { border-collapse: collapse; width: 100%; font-size: 15px; }
    th, td { border: 1px solid #ccc; padding: 6px; text-align: left; vertical-align: top; }
    tr.here td { background: #fff3c4; font-weight: bold; }
    .hash { font-family: monospace; font-size: 11px; word-wrap: break-word; word-break: break-all; }
    .pick, .soon, .note { background: #f2f6fb; border: 1px solid #c9d8ea; padding: 10px; }
    a { color: #0b57d0; }
    footer { margin-top: 40px; font-size: 14px; color: #555; }
  </style>
</head>
<body>
  <h1>e-Baiboly</h1>
  <p>Ny Baiboly malagasy (1865) sy ny fihirana, tsy mila Internet, ho an'ny finday Android rehetra.<br>
    <small>La Bible malgache et les cantiques, hors ligne, pour tous les téléphones Android.</small></p>
  <p id="you"></p>

  <h2 id="android7">Android 7.0 na vaovao kokoa / et plus récent — version ${escapeHtml(version)}</h2>
${modern}
  <p class="note">Ny e-Baiboly avy amin'ny Google Play sy ny avy eto dia tsy afaka manavao ny iray sy ny iray.<br>
    <small>La copie installée depuis Google Play et celle de ce site ne peuvent pas se mettre à jour l'une l'autre.</small></p>

  <h2 id="ancien">Android 1.6 hatramin'ny / à 6.0</h2>
${old}

  <h2>Ahoana no fametrahana azy? / Comment l'installer ?</h2>
  <ol>
    <li>Tsindrio ny rakitra .apk mifanaraka amin'ny findainao.<br><small>Touchez le fichier .apk qui correspond à votre téléphone.</small></li>
    <li>Rehefa vita ny fakana azy, sokafy ilay rakitra.<br><small>Une fois téléchargé, ouvrez le fichier.</small></li>
    <li>Raha mangataka alalana ny finday, avelao ny « Loharano tsy fantatra » (Sources inconnues), dia tsindrio « Installer ».<br><small>Si le téléphone le demande, autorisez les « sources inconnues », puis touchez « Installer ».</small></li>
  </ol>

  <h2>Zarao / Partagez</h2>
  <p>Tsy mila Internet ny namanao: alefaso aminy amin'ny Bluetooth, Xender, SHAREit na karatra SD ilay rakitra .apk.<br>
    <small>Votre entourage n'a pas besoin d'Internet : envoyez-lui le fichier .apk par Bluetooth, Xender, SHAREit ou carte SD.</small></p>

  <h2>Fiarovana / Sécurité</h2>
  <p>Raiso eto ihany ny e-Baiboly. Ny SHA-256 eo amin'ny tabilao no hanamarinana fa tsy niova ilay rakitra.<br>
    <small>Ne téléchargez e-Baiboly qu'ici. Le SHA-256 du tableau permet de vérifier que le fichier n'a pas été modifié.</small></p>
${cert}
  <footer><a href="../">e-Baiboly</a> · <a href="${REPO_URL}/releases">GitHub Releases</a></footer>

  <script>
    // ES3 only: this must run on Android 2.x browsers. Works without it too.
    (function () {
      var ua = navigator.userAgent || '';
      var m = /Android (\\d+)(?:\\.(\\d+))?/.exec(ua);
      if (!m) return;
      var major = parseInt(m[1], 10), minor = parseInt(m[2] || '0', 10);
      var you = document.getElementById('you');
      if (you) you.innerHTML = 'Android ' + major + '.' + minor + ' no ananao. <small>Votre téléphone : Android ' + major + '.' + minor + '.</small>';
      if (major < 7) {
        location.hash = 'ancien';
        var a = document.getElementById('apk-ancien');
        if (a) a.className = 'here';
        return;
      }
      // navigator.platform says the processor most phone browsers run on;
      // armv8l is a 64-bit chip running 32-bit Android, which needs armv7.
      var p = (navigator.platform || '').toLowerCase(), abi = 'universal';
      if (p.indexOf('aarch64') >= 0 || p.indexOf('arm64') >= 0) abi = 'arm64-v8a';
      else if (p.indexOf('arm') >= 0) abi = 'armeabi-v7a';
      else if (p.indexOf('x86_64') >= 0) abi = 'x86_64';
      else if (p.indexOf('i686') >= 0 || p.indexOf('x86') >= 0) abi = 'x86';
      var row = document.getElementById('apk-' + abi);
      if (row) row.className = 'here';
    })();
  </script>
</body>
</html>
`;
};

const main = () => {
  const {version} = JSON.parse(fs.readFileSync(path.join(REPO_ROOT, 'package.json'), 'utf8'));
  const versionCode = versionCodeFromGradle(
    fs.readFileSync(path.join(REPO_ROOT, 'android/app/build.gradle'), 'utf8'),
  );
  const sumsText = fs.existsSync(SUMS_PATH) ? fs.readFileSync(SUMS_PATH, 'utf8') : '';
  const apks = parseSums(sumsText, version);
  const ancien = parseAncien(sumsText, version);
  if (apks.length && !apks.some(a => a.abi === 'universal')) {
    throw new Error(`${SUMS_PATH} has no universal APK for ${version}`);
  }
  const certSha256 = process.env.SIGNING_CERT_SHA256 || '';

  fs.mkdirSync(OUT_DIR, {recursive: true});
  fs.writeFileSync(path.join(OUT_DIR, 'index.html'), renderPage({version, apks, ancien, certSha256}));
  fs.writeFileSync(
    path.join(OUT_DIR, 'latest.json'),
    JSON.stringify(buildLatest({version, versionCode, apks, ancien}), null, 2) + '\n',
  );
  console.log(
    `docs/download/ written for ${version} (versionCode ${versionCode}), ${apks.length} APK(s) listed` +
      (ancien ? ', and the one for old phones.' : '.'),
  );
};

if (require.main === module) {
  try {
    main();
  } catch (e) {
    console.error(`build:download-page: ${e.message}`);
    process.exit(1);
  }
}

module.exports = {versionCodeFromGradle, parseSums, parseAncien, buildLatest, renderPage};
