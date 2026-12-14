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
 * docs/download/e-baiboly.png, telefaona(-kely).jpg, teny(-kely).jpg and partage.jpg
 * (link preview) are kept in git, not generated.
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
  'armeabi-v7a': 'ARM 32 bits',
  'arm64-v8a': "ARM 64 bits (ny ankamaroan'ny finday / la plupart des téléphones)",
  x86: 'Intel 32 bits',
  x86_64: 'Intel 64 bits (Chromebook)',
  universal: "Ho an'ny finday rehetra, lehibe kokoa / pour tous, plus gros",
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

const FONTS_URL = 'https://fonts.googleapis.com/css2?family=Atkinson+Hyperlegible:wght@400;700&family=Literata:wght@700&display=swap';
const PLAY_URL = 'https://play.google.com/store/apps/details?id=com.ebaiboly.app';
const APP_STORE_URL = 'https://apps.apple.com/app/id6812651289';
const PRIVACY_URL = 'https://arotiana137-51.github.io/ebaiboly-privacy-policy/privacy-policy.html';

const mo = bytes => (bytes ? `${Math.round(bytes / 1e6)} Mo` : '');
const meta = (size, version) => [mo(size), `version ${version}`].filter(Boolean).join(' · ');

// Line icons for the feature list (old browsers without SVG just skip them).
const icon = d =>
  `<svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${d}</svg>`;
const ICONS = {
  search: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="M15.5 15.5 21 21"/>',
  cult: '<path d="M5 4h14v16H5z"/><path d="M9 9h6M9 13h6M9 17h3"/>',
  book: '<path d="M4 5c3-1.5 5.5-1.5 8 0v15c-2.5-1.5-5-1.5-8 0z"/><path d="M12 5c2.5-1.5 5-1.5 8 0v15c-3-1.5-5.5-1.5-8 0"/>',
  heart: '<path d="M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  creed: '<path d="M12 3v18M7 8h10"/>',
  bubble: '<path d="M4 5h16v11H10l-6 4z"/>',
  widget: '<rect x="3" y="3" width="8" height="8" rx="2"/><rect x="13" y="3" width="8" height="8" rx="2"/><rect x="3" y="13" width="8" height="8" rx="2"/><rect x="13" y="13" width="8" height="8" rx="2"/>',
  colour: '<circle cx="12" cy="12" r="9"/><circle cx="8.5" cy="10" r="1.2"/><circle cx="12" cy="7.5" r="1.2"/><circle cx="15.5" cy="10" r="1.2"/><path d="M12 21a3 3 0 0 1 0-6h2"/>',
};

// Malagasy wording to be checked by the owner. Feature names are the app's own.
const FEATURES = [
  ['bubble', 'Teny ho anao', 'Lazao izay iainanao, dia mahazo andininy mifanaraka aminao isan\'andro ianao.', 'Dites ce que vous vivez : chaque jour, un verset qui vous correspond.'],
  ['widget', 'Widget', 'Andinin-teny eo amin\'ny écran d\'accueil, miova isan\'andro arakaraka izay iainanao.', 'Un verset sur l\'écran d\'accueil, qui change chaque jour selon ce que vous vivez.'],
  ['search', 'Fikarohana', 'Tadiavo teny iray ao amin\'ny Baiboly sy ny fihirana rehetra.', 'Cherchez un mot dans toute la Bible et tous les cantiques.'],
  ['cult', 'Fotoam-pivavahana', 'Alaharo mialoha ny vakiteny sy ny hira, dia tsindrio fotsiny ‹ › mandritra ny fotoana.', 'Préparez les lectures et les cantiques du culte, puis passez de l\'un à l\'autre avec ‹ ›.'],
  ['book', 'Diksionera', '3 167 teny ao amin\'ny Baiboly voahazava.', '3 167 mots de la Bible expliqués.'],
  ['heart', 'Ankafizina sy Naoty', 'Tehirizo ny andininy tianao ary soraty ny eritreritrao.', 'Gardez vos versets préférés et notez vos réflexions.'],
  ['sun', 'Sakafom-panahy', 'Andinin\'tsoratra masina iray isa-maraina amin\'ny 7 ora.', 'Un verset chaque matin à 7 h.'],
  ['creed', 'Fanekem-pinoana', 'Apostolika, Nikeana, araka ny Soratra Masina, sy ny an\'ireo vavolombelona.', 'Les confessions de foi apostolique, de Nicée et les autres.'],
  ['colour', 'Loko manokana', 'Safidio ny loko tianao ampiasaina ato anatin\'ny e-Baiboly.', 'Choisissez la couleur de l\'app.'],
];

// Situations offered by "Teny ho anao" (SituationId in src/constants/lifeSituations.ts).
const SITUATIONS = 43;

// Counted in the bundled databases (Books, Verses, Hymns, Dictionary).
const FIGURES = [
  ['66', 'boky', 'livres'],
  ['31 099', 'andininy', 'versets'],
  ['1 312', 'fihirana', 'cantiques'],
  ['3 167', 'teny voahazava', 'mots expliqués'],
];

const NEVER = [
  ['Ny laharan\'ny olona fantatrao', 'Vos contacts'],
  ['Ny SMS', 'Vos SMS'],
  ['Ny toerana misy anao', 'Votre position'],
  ['Ny fakantsary', 'L\'appareil photo'],
  ['Ny mikrô', 'Le micro'],
];

// The page must open on the oldest phone browsers: no CSS variables, no
// flexbox, grid only inside @supports, ES3 script. Without the script (or on a
// computer) it shows every file; on a phone the script shows only the right one.
const CSS = `
    html{-webkit-text-size-adjust:100%}
    *{-webkit-box-sizing:border-box;box-sizing:border-box}
    body{margin:0;background:#FBF3E6;color:#2B2116;font:17px/1.55 "Atkinson Hyperlegible",Roboto,"Segoe UI",Helvetica,Arial,sans-serif}
    h1,h2,h3,.brand,.fig b,.verse p,.never h3,.share b{font-family:Literata,Georgia,"Times New Roman",serif}
    a{color:#007991}
    a:focus{outline:3px solid #FFD60A;outline-offset:2px}
    small{font-size:15px;color:#6B5A44}
    img{max-width:100%;border:0}
    .wrap{max-width:1160px;margin:0 auto;padding:0 20px}
    .hero{background:#004E64;color:#fff;padding:0 0 8px}
    .top{padding:18px 0 0}
    .brand{color:#fff;text-decoration:none;font-weight:700;font-size:20px}
    .brand img{vertical-align:middle;margin-right:10px;-webkit-border-radius:10px;border-radius:10px}
    h1{font-size:38px;line-height:1.08;margin:30px 0 0}
    h1 small{display:block;color:#BFE0E8;font:400 18px/1.4 "Atkinson Hyperlegible",Roboto,Arial,sans-serif;margin-top:10px}
    .nw{white-space:nowrap}
    .lead{color:#E3F1F4;margin:18px 0 0;max-width:34em}
    .lead small{color:#BFE0E8}
    .card{background:#FBF3E6;color:#2B2116;-webkit-border-radius:20px;border-radius:20px;padding:20px;margin-top:26px;max-width:520px;-webkit-box-shadow:0 18px 40px rgba(0,0,0,.28);box-shadow:0 18px 40px rgba(0,0,0,.28)}
    .card p{margin:0 0 10px}
    .st{display:none}
    .st-pc{display:block}
    .js .st-pc{display:none}
    .ios .st-ios,.old .st-old,.new .st-new,.unk .st-unk{display:block}
    .you{font-weight:700;font-size:19px;line-height:1.35}
    .you small{font-weight:400}
    .btn{display:block;background:#FFD60A;color:#2B2116;text-decoration:none;font-weight:700;font-size:20px;line-height:1.25;text-align:center;padding:14px 16px;margin:14px 0 8px;-webkit-border-radius:14px;border-radius:14px}
    .btn small{display:block;font-size:15px;font-weight:400;color:#4A3D2A}
    .btn.teal{background:#007991;color:#fff}
    .btn.teal small{color:#D6EEF3}
    .btn.off{background:#F2E6D5;color:#6B5A44}
    .meta{font-size:14px;color:#6B5A44;text-align:center}
    .aside{font-size:15px}
    .url{font-weight:700;color:#004E64;word-wrap:break-word}
    .shot{max-width:410px;margin:34px auto 0}
    .shot div{padding-top:122%;background:url(telefaona-kely.jpg) 0 0 no-repeat;-webkit-background-size:100% auto;background-size:100% auto}
    .band{padding:56px 0}
    h2{font-size:30px;line-height:1.12;margin:0 0 26px;color:#004E64}
    h2 small{display:block;font:400 17px/1.4 "Atkinson Hyperlegible",Roboto,Arial,sans-serif;margin-top:8px}
    h3{font-size:20px;line-height:1.25;margin:0 0 6px}
    h3 small{display:block;font:400 15px/1.4 "Atkinson Hyperlegible",Roboto,Arial,sans-serif}
    .figs{padding:44px 0 6px}
    .fig{display:inline-block;vertical-align:top;width:49%;margin:0 0 16px}
    .fig b{display:block;font-size:34px;line-height:1.1;color:#004E64}
    .fig span{display:block;font-weight:700}
    .fig small{font-size:14px}
    .feat{display:block;margin:0 0 26px;padding-left:46px;position:relative}
    .feat svg{position:absolute;left:0;top:0;color:#007991}
    .feat b{display:block;font-size:19px}
    .teny{background:#EDE3D3;color:#2B2116;padding:56px 0}
    .teny h2{color:#004E64}
    .teny small{color:#6B5A44}
    .teny .big{font-size:19px;max-width:34em;margin:0}
    .tsteps{list-style:none;margin:28px 0;padding:0;counter-reset:t}
    .tsteps li{position:relative;padding:0 0 0 54px;margin:0 0 22px;counter-increment:t}
    .tsteps li:before{content:counter(t);position:absolute;left:0;top:0;width:38px;height:38px;line-height:38px;text-align:center;-webkit-border-radius:19px;border-radius:19px;background:#007991;color:#fff;font-weight:700}
    .tsteps b{display:block;font-size:19px}
    .priv{background:#fff;color:#2B2116;-webkit-border-radius:16px;border-radius:16px;padding:16px 18px;margin:0;font-size:16px}
    .teny .pic{max-width:410px;margin:30px auto 0}
    .teny .pic div{padding-top:122%;background:url(teny-kely.jpg) 0 0 no-repeat;-webkit-background-size:100% auto;background-size:100% auto}
    .verse{background:#007991;color:#fff;text-align:center;padding:54px 0}
    .verse p{font-size:26px;line-height:1.3;font-weight:700;max-width:24em;margin:0 auto}
    .verse small{display:block;color:#D6EEF3;font-size:17px;margin-top:14px}
    .col{margin-bottom:34px}
    .scroll{overflow-x:auto}
    table{width:100%;border-collapse:collapse;font-size:15px;margin:10px 0 14px}
    th{text-align:left;font-size:13px;color:#6B5A44;padding:8px 12px 8px 0;border-bottom:2px solid #E2D1BB}
    td{padding:12px 12px 12px 0;border-bottom:1px solid #E2D1BB;vertical-align:top}
    td a{font-weight:700;text-decoration:none}
    tr.here td{background:#FFF1A8}
    .h{font-family:Menlo,Consolas,monospace;font-size:12px;color:#6B5A44;word-wrap:break-word;word-break:break-all}
    td .h{display:block;margin-top:4px;font-weight:400}
    .soon{background:#F2E6D5;-webkit-border-radius:16px;border-radius:16px;padding:16px 18px;margin:10px 0}
    .card .soon{background:#fff}
    .note{font-size:15px;color:#6B5A44}
    .phone .list{display:none}
    .phone.all .list{display:block}
    .safe{background:#F2E6D5}
    .why{font-size:19px;max-width:40em;margin:0 0 34px}
    .why small{font-size:16px}
    .facts{margin:0 0 30px}
    .fact{padding:14px 0;border-top:1px solid #E2D1BB}
    .fact b{display:block;color:#004E64;font-size:14px}
    .never{background:#004E64;color:#fff;-webkit-border-radius:20px;border-radius:20px;padding:24px}
    .never h3{color:#fff;margin-bottom:14px}
    .never h3 small{color:#BFE0E8;font-family:"Atkinson Hyperlegible",Roboto,Arial,sans-serif}
    .never ul{list-style:none;margin:0;padding:0}
    .never li{position:relative;padding:9px 0 9px 40px;border-top:1px solid rgba(255,255,255,.15)}
    .never li small{color:#BFE0E8}
    .never li:before,.never li:after{content:"";position:absolute;left:8px;top:21px;width:18px;height:3px;background:#FFD60A;-webkit-border-radius:2px;border-radius:2px;-webkit-transform:rotate(45deg);transform:rotate(45deg)}
    .never li:after{-webkit-transform:rotate(-45deg);transform:rotate(-45deg)}
    .warn{font-weight:700;margin:28px 0 0}
    .expert{font-size:14px;margin:20px 0 0;color:#6B5A44}
    .steps{list-style:none;margin:0;padding:0;counter-reset:s}
    .steps li{position:relative;padding:0 0 0 54px;margin:0 0 24px;counter-increment:s}
    .steps li:before{content:counter(s);position:absolute;left:0;top:0;width:38px;height:38px;line-height:38px;text-align:center;-webkit-border-radius:19px;border-radius:19px;background:#004E64;color:#fff;font-weight:700}
    .share{background:#FFD60A;color:#2B2116;-webkit-border-radius:20px;border-radius:20px;padding:22px;margin-top:12px}
    .share b{display:block;font-size:22px;margin-bottom:6px}
    .share small{color:#4A3D2A}
    .foot{background:#00384A;color:#D6EEF3;padding:34px 0;font-size:15px}
    .foot a{color:#fff}
    .foot p{margin:0 0 8px}
    @media (max-width:640px){
      thead{display:none}
      table,tbody,tr{display:block;width:100%}
      tr{padding:12px 0;border-bottom:1px solid #E2D1BB}
      td{display:inline;border:0;padding:0}
      td:first-child{display:block;padding-bottom:4px}
      td+td+td:before{content:" · "}
    }
    @media (min-width:700px){
      h1{font-size:52px}
      h2{font-size:38px}
      .card{padding:26px}
      .fig{width:24%}
      .fig b{font-size:44px}
      .feat{display:inline-block;vertical-align:top;width:47%;margin-right:2%}
      .verse p{font-size:34px}
    }
    @media (min-width:1000px){
      .feat{width:31%}
    }
    @supports (display:grid){
      @media (min-width:880px){
        .hero{padding-bottom:0}
        .hero .wrap{display:grid;grid-template-columns:minmax(0,1fr) 480px;column-gap:48px;align-items:end}
        .top{grid-column:1/-1}
        .intro{padding-bottom:60px}
        .shot{margin:20px 0 0;max-width:480px}
        .shot div{background-image:url(telefaona.jpg)}
        .teny .wrap{display:grid;grid-template-columns:minmax(0,1fr) 480px;column-gap:48px;align-items:center}
        .teny .pic{max-width:480px;margin:0}
        .teny .pic div{background-image:url(teny.jpg)}
        .cols,.safe .two{display:grid;grid-template-columns:minmax(0,1.5fr) minmax(0,1fr);column-gap:56px;align-items:start}
        .steps{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));column-gap:36px}
      }
    }
    @media (prefers-color-scheme:dark){
      body{background:#141414;color:#EDEDED}
      small,.note,.meta,th,.h,.expert{color:#A9A196}
      a{color:#5CC6DD}
      h2,.url,.fact b,.fig b{color:#7FD3E6}
      .card{background:#1F1F1F;color:#EDEDED}
      .card small{color:#A9A196}
      .soon,.card .soon,.btn.off{background:#2A2A2A;color:#EDEDED}
      .safe{background:#1B1B1B}
      th,td,tr,.fact{border-color:#333}
      tr.here td{background:#3B3412}
      .feat svg{color:#5CC6DD}
      .verse{background:#00566B}
      .foot{background:#002A37}
    }`;

const renderPage = ({version, apks, ancien = null, certSha256}) => {
  const e = escapeHtml;
  const universal = apks.find(a => a.abi === 'universal');
  const lightest = Math.min(...apks.map(a => a.size).filter(Boolean));
  const oldUrl = ancien ? apkUrl(version, ancien.name) : '';
  const btn = (href, mg, fr, cls = '') =>
    `<a class="btn${cls}" href="${e(href)}">${mg}<small>${fr}</small></a>`;

  const soonNew = `<p class="soon">Ho avy tsy ho ela. Mandritra izany, ampiasao ny <a href="${PLAY_URL}">Google Play</a>.<br>
          <small>Bientôt disponible. En attendant, utilisez Google Play.</small></p>`;
  const soonOld = `<p class="soon">Eo am-panamboarana ny e-Baiboly ho an'ireo finday ireo, miaraka amin'ny fahafahana rehetra. Ho avy tsy ho ela.<br>
          <small>L'application pour ces téléphones, avec toutes les fonctions, est en préparation.</small></p>`;

  const row = (id, href, name, hint, size, sha) => `            <tr id="${e(id)}">
              <td><a href="${e(href)}">${e(name)}</a><span class="h">SHA-256 ${e(sha)}</span></td>
              <td>${e(hint)}</td>
              <td>${e(mo(size))}</td>
            </tr>`;
  const table = rows => `<div class="scroll"><table>
          <thead><tr><th>Rakitra / Fichier</th><th>Finday / Téléphone</th><th>Habe / Taille</th></tr></thead>
          <tbody>
${rows}
          </tbody>
        </table></div>`;

  const listNew = apks.length
    ? `${table(apks.map(a => row(`apk-${a.abi}`, apkUrl(version, a.name), a.name, ABI_HINTS[a.abi], a.size, a.sha256)).join('\n'))}
        <p class="note">Tsy fantatrao izay hakana? Raiso ilay <a href="${e(apkUrl(version, universal.name))}">universel</a>.<br>
          <small>Vous ne savez pas lequel prendre ? Prenez l'universel.</small></p>`
    : soonNew;
  const listOld = ancien
    ? `${table(row('apk-ancien', oldUrl, ancien.name, 'Android 1.6 – 6.0', ancien.size, ancien.sha256))}
        <p class="note">Rindrankajy misaraka io: tsy manolo ny e-Baiboly avy amin'ny Google Play izy, ary tsy soloin'io koa.<br>
          <small>C'est une application à part : elle ne remplace pas celle de Google Play, et celle-ci ne la remplace pas.</small></p>`
    : soonOld;

  // What the script needs to point the button at this phone's processor.
  const picks = {};
  apks.forEach(a => {
    picks[a.abi] = {u: e(apkUrl(version, a.name)), z: e(meta(a.size, version))};
  });

  const figures = FIGURES.map(([n, mg, fr]) => `<div class="fig"><b>${n}</b><span>${mg}</span><small>${fr}</small></div>`).join('\n        ');
  const features = FEATURES.map(
    ([ic, name, mg, fr]) => `<div class="feat">${icon(ICONS[ic])}<b>${name}</b>${mg}<br><small>${fr}</small></div>`,
  ).join('\n        ');
  const never = NEVER.map(([mg, fr]) => `<li>${mg}<br><small>${fr}</small></li>`).join('\n            ');

  return `<!DOCTYPE html>
<html lang="mg">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Alaivo ny e-Baiboly</title>
  <meta name="description" content="Alaivo maimaimpoana ny e-Baiboly: Baiboly malagasy (1865) sy fihirana FFPM, Fifohazana, Fanampiny, Antema, tsy mila Internet, ho an'ny finday Android rehetra, na ireo taloha aza. Téléchargez la Bible malgache hors ligne.">
  <meta name="theme-color" content="#004E64">
  <link rel="icon" href="e-baiboly.png">
  <link rel="canonical" href="${PAGE_URL}">
  <meta property="og:type" content="website">
  <meta property="og:site_name" content="e-Baiboly">
  <meta property="og:title" content="Alaivo ny e-Baiboly">
  <meta property="og:description" content="Baiboly malagasy sy fihirana, maimaimpoana ary tsy mila Internet, ho an'ny finday Android rehetra, na ireo taloha aza.">
  <meta property="og:url" content="${PAGE_URL}">
  <meta property="og:image" content="${PAGE_URL}partage.jpg">
  <meta property="og:image:width" content="1200">
  <meta property="og:image:height" content="630">
  <meta name="twitter:card" content="summary_large_image">
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <script>
    // Old phone browsers would get the fonts as large TTF files: they keep their own.
    if (document.fonts) {
      var f = document.createElement('link');
      f.rel = 'stylesheet';
      f.href = '${FONTS_URL}';
      document.getElementsByTagName('head')[0].appendChild(f);
    }
  </script>
  <style>${CSS}
  </style>
</head>
<body>
  <div class="hero">
    <div class="wrap">
      <div class="top"><a class="brand" href="../"><img src="e-baiboly.png" width="40" height="40" alt="">e-Baiboly</a></div>
      <div class="intro">
        <h1>Alaivo ny <span class="nw">e-Baiboly</span><small>Téléchargez e-Baiboly</small></h1>
        <p class="lead">Ny Baiboly malagasy (1865) sy ny fihirana FFPM, Fifohazana, Fanampiny ary Antema. Maimaimpoana ary tsy mila Internet.<br>
          <small>La Bible malgache (1865) et les cantiques FFPM, Fifohazana, Fanampiny et Antema. Gratuite, sans Internet.</small></p>
        <div class="card">
          <div class="st st-pc">
            <p class="you">Sokafy amin'ny findainao ity pejy ity: hasehony anao izay mety aminy.<br>
              <small>Ouvrez cette page sur votre téléphone : elle vous montrera le fichier qui lui convient.</small></p>
            <p class="url">arotiana137-51.github.io/e-Baiboly/download</p>
            ${btn('#lisitra', 'Jereo ny rakitra rehetra', 'Voir tous les fichiers', ' teal')}
            <p class="meta"><a href="${PLAY_URL}">Google Play</a> · <a href="${APP_STORE_URL}">App Store</a></p>
          </div>
          <div class="st st-new">
            <p class="you">Android 7.0 na vaovao kokoa no ananao.<br>
              <small>Votre téléphone : Android 7.0 ou plus récent.</small></p>
            ${universal
              ? `<a class="btn" id="go-new" href="${e(apkUrl(version, universal.name))}">Alaivo ny e-Baiboly<small>Télécharger e-Baiboly</small></a>
            <p class="meta" id="sz-new">${e(meta(universal.size, version))}</p>
            <p class="aside" id="lighter">Misy rakitra maivana kokoa${isFinite(lightest) ? ` (${e(mo(lightest))})` : ''} ao amin'ny <a class="all-btn" href="#lisitra">lisitra</a>, raha fantatrao ny karazana processeur-nao.<br>
              <small>Des fichiers plus légers sont dans la <a class="all-btn" href="#lisitra">liste</a>, si vous connaissez le processeur de votre téléphone.</small></p>`
              : soonNew}
            <p class="aside">Manana Google Play ianao? Aleo <a href="${PLAY_URL}">alaina ao</a>, fa ho azy ny fanavaozana.<br>
              <small>Vous avez Google Play ? Prenez-la plutôt <a href="${PLAY_URL}">là-bas</a> : les mises à jour s'y font toutes seules.</small></p>
            <p class="aside"><a class="all-btn" href="#lisitra">Hijery ny rakitra rehetra</a> <small>· Voir tous les fichiers</small></p>
          </div>
          <div class="st st-old">
            <p class="you"><span id="ver-mg">Android 6.0 na taloha kokoa</span> no ananao.<br>
              <small>Votre téléphone : <span id="ver-fr">Android 6.0 ou plus ancien</span>.</small></p>
            ${ancien
              ? `<p>Ho azy ity: ny e-Baiboly ho an'ny finday taloha, misy ny fahafahana rehetra.<br>
              <small>Pour lui : e-Baiboly pour téléphones anciens, avec toutes les fonctions.</small></p>
            ${btn(oldUrl, 'Alaivo ny e-Baiboly', 'Télécharger e-Baiboly')}
            <p class="meta">${e(meta(ancien.size, version))}</p>`
              : soonOld}
            <p class="aside"><a href="#fiarovana">Nahoana no tsy ao amin'ny Google Play?</a> <small>· Pourquoi pas sur Google Play ?</small></p>
          </div>
          <div class="st st-unk">
            <p class="you">Android firy no ananao?<br>
              <small>Quelle version d'Android avez-vous ?</small></p>
            <p class="meta">Paramètres › À propos du téléphone</p>
            ${universal ? btn(apkUrl(version, universal.name), 'Android 7.0 na vaovao kokoa', `Android 7.0 ou plus récent · ${e(meta(universal.size, version))}`) : ''}
            ${ancien
              ? btn(oldUrl, 'Android 1.6 – 6.0', `Téléphones anciens · ${e(meta(ancien.size, version))}`)
              : btn('#ancien', 'Android 1.6 – 6.0', 'Bientôt disponible', ' off')}
          </div>
          <div class="st st-ios">
            <p class="you">Ao amin'ny App Store ny e-Baiboly ho an'ny iPhone sy iPad.<br>
              <small>Sur iPhone et iPad, e-Baiboly est sur l'App Store.</small></p>
            ${btn(APP_STORE_URL, 'App Store', "Ouvrir l'App Store")}
          </div>
        </div>
      </div>
      <div class="shot"><div role="img" aria-label="e-Baiboly: Teny ho anao sy Marka 16"></div></div>
    </div>
  </div>

  <div class="teny" id="teny-ho-anao">
    <div class="wrap">
      <div class="tx">
        <h2>Teny ho anao<small>Une parole pour vous, selon ce que vous vivez</small></h2>
        <p class="big">Lazao amin'ny e-Baiboly izay iainanao ankehitriny, dia hitondra teny mifanaraka aminao isan'andro izy.<br>
          <small>Dites à e-Baiboly ce que vous traversez : chaque jour, elle vous apporte une parole qui vous correspond.</small></p>
        <ol class="tsteps">
          <li><b>Manahoana ny toe-ponao?</b>Fanontaniana iray isaky ny pejy, ary azonao atao ny tsy milaza.<br>
            <small>Une question à la fois, et vous pouvez choisir de ne rien dire.</small></li>
          <li><b>Safidio izay iainanao</b>${SITUATIONS} toe-javatra: Fisaonana, Aretina, Mahatsiaro ho irery, Fianarana sy fanadinana, Miandry ela…<br>
            <small>${SITUATIONS} situations : deuil, maladie, solitude, examens, longue attente…</small></li>
          <li><b>Teny isan'andro</b>Ny widget sy ny fampahatsiahivana no mitondra andininy iray isan'andro avy amin'ny programanao.<br>
            <small>Le widget et les rappels vous apportent chaque jour un verset de votre parcours.</small></li>
        </ol>
        <p class="priv">Tsy miala amin'ny findainao mihitsy ny safidinao, ary ny andininy ihany no hita eo amin'ny widget: tsy misy mahalala izay iainanao.<br>
          <small>Vos choix ne quittent jamais le téléphone, et le widget n'affiche que le verset : personne ne sait ce que vous traversez.</small></p>
      </div>
      <div class="pic"><div role="img" aria-label="Teny ho anao: safidy sy widget eo amin'ny écran d'accueil"></div></div>
    </div>
  </div>

  <div class="figs">
    <div class="wrap">
        ${figures}
    </div>
  </div>

  <div class="band" id="anatiny">
    <div class="wrap">
      <h2>Ao anatiny<small>Ce qu'elle contient</small></h2>
        ${features}
    </div>
  </div>

  <div class="verse">
    <div class="wrap">
      <p>« Fanilon'ny tongotro sy fanazavana ny lalako ny teninao. »<small>Salamo 119:105</small></p>
    </div>
  </div>

  <div class="band list" id="lisitra">
    <div class="wrap">
      <h2>Ny rakitra rehetra<small>Tous les fichiers</small></h2>
      <div class="cols">
        <div class="col" id="android7">
          <h3>Android 7.0 na vaovao kokoa<small>Android 7.0 et plus récent · version ${e(version)}</small></h3>
        ${listNew}
          <p class="note">Ny e-Baiboly avy amin'ny Google Play sy ny avy eto dia tsy afaka manavao ny iray sy ny iray.<br>
            <small>La copie installée depuis Google Play et celle de ce site ne peuvent pas se mettre à jour l'une l'autre.</small></p>
        </div>
        <div class="col" id="ancien">
          <h3>Finday taloha: Android 1.6 – 6.0<small>Téléphones anciens : Android 1.6 à 6.0</small></h3>
        ${listOld}
        </div>
      </div>
    </div>
  </div>

  <div class="band safe" id="fiarovana">
    <div class="wrap">
      <h2>Azo antoka toy ny ao amin'ny Google Play<small>Aussi sûre que sur Google Play</small></h2>
      <p class="why">Android 7.0 farafahakeliny no takian'ny e-Baiboly ao amin'ny Google Play, ka tsy afaka mametraka azy intsony ny finday taloha kokoa. Izay irery no antony nanaovanay ity pejy ity: mba hahazoan'ny rehetra ny Baiboly, na dia tsy manana Google Play aza.<br>
        <small>Sur Google Play, e-Baiboly demande au moins Android 7.0 : les téléphones plus anciens ne peuvent plus l'installer. C'est la seule raison de cette page : que chacun puisse avoir la Bible, même sans Google Play.</small></p>
      <div class="two">
        <div class="facts">
          <div class="fact"><b>Mpamoaka / Éditeur</b>Izahay mamoaka ny e-Baiboly ao amin'ny Google Play ihany no mamoaka ireo rakitra ireo.<br>
            <small>Les fichiers sont publiés par ceux qui publient e-Baiboly sur Google Play.</small></div>
          <div class="fact"><b>Sonia / Signature</b>Mitondra ny sonianay ny rakitra tsirairay. Tsy manaiky fanavaozana tsy mitondra io sonia io ny Android, ka tsy misy afaka manolo azy amin'ny dika novaina.<br>
            <small>Chaque fichier porte notre signature. Android refuse toute mise à jour qui n'a pas la même : personne ne peut la remplacer par une copie modifiée.</small></div>
          <div class="fact"><b>Kaody / Code</b>Azon'ny rehetra jerena sy hamarinina ao amin'ny <a href="${REPO_URL}">GitHub</a> ny kaody nanaovana azy.<br>
            <small>Le code source est public : chacun peut le lire et le vérifier.</small></div>
          <div class="fact"><b>Vidiny / Prix</b>Maimaimpoana. Tsy misy dokambarotra, tsy mila kaonty.<br>
            <small>Gratuite. Pas de publicité, pas de compte.</small></div>
        </div>
        <div class="never">
          <h3>Tsy angatahany mihitsy<small>Ce qu'elle ne demande jamais</small></h3>
          <ul>
            ${never}
          </ul>
        </div>
      </div>
      <p class="warn">Raiso eto na ao amin'ny Google Play ihany ny e-Baiboly.<br>
        <small>Ne prenez e-Baiboly qu'ici ou sur Google Play.</small></p>
${certSha256
    ? `      <p class="expert">Ho an'ny manam-pahaizana: SHA-256 an'ny sonia. Ny an'ny rakitra tsirairay dia ao amin'ny lisitra.<br>
        Pour les experts : empreinte SHA-256 du certificat de signature ; celle de chaque fichier est dans la liste.<br>
        <span class="h">${e(certSha256)}</span></p>\n`
    : ''}    </div>
  </div>

  <div class="band">
    <div class="wrap">
      <h2>Ahoana no fametrahana azy?<small>Comment l'installer ?</small></h2>
      <ol class="steps">
        <li>Tsindrio ny bokotra hakana ilay rakitra.<br><small>Touchez le bouton pour télécharger le fichier.</small></li>
        <li>Rehefa tonga ilay rakitra, sokafy.<br><small>Une fois téléchargé, ouvrez le fichier.</small></li>
        <li>Raha mangataka alalana ny finday, ekeo ny « Loharano tsy fantatra » (Sources inconnues), dia tsindrio « Installer ». Manontany izany izy amin'ny app rehetra tsy avy amin'ny Google Play.<br>
          <small>Si le téléphone le demande, autorisez les « sources inconnues », puis touchez « Installer ». Il le demande pour toute app qui ne vient pas de Google Play.</small></li>
      </ol>
      <div class="share"><b>Zarao</b>Tsy mila Internet ny namanao: alefaso aminy amin'ny Bluetooth, Xender, SHAREit na karatra SD ilay rakitra .apk.<br>
        <small>Partagez : votre entourage n'a pas besoin d'Internet. Envoyez-lui le fichier .apk par Bluetooth, Xender, SHAREit ou carte SD.</small></div>
    </div>
  </div>

  <div class="foot">
    <div class="wrap">
      <p><a href="../">e-Baiboly</a> · <a href="${PLAY_URL}">Google Play</a> · <a href="${APP_STORE_URL}">App Store</a> · <a href="${REPO_URL}">GitHub</a> · <a href="${PRIVACY_URL}">Tsiambaratelo / Confidentialité</a></p>
      <p>arotianarandria@proton.me</p>
      <p>© 2026 Arotiana Randrianasolo</p>
    </div>
  </div>

  <script>
    // ES3 only: this must run on Android 2.x browsers. The page works without it.
    (function () {
      var A = ${JSON.stringify(picks).replace(/</g, '\\u003c')};
      var ua = navigator.userAgent || '', h = location.hash, t = /^#android-(\\d+)$/.exec(h);
      // Preview from a computer: #android-5, #android-14, #android (version unknown), #iphone.
      if (t) ua = 'Linux; Android ' + t[1] + '.0';
      else if (h === '#android') ua = 'Opera Mini; Android';
      else if (h === '#iphone') ua = 'iPhone';
      var m = /Android (\\d+)(?:\\.(\\d+))?/.exec(ua), kind;
      if (/iPhone|iPad|iPod/.test(ua)) kind = 'ios';
      else if (m) kind = parseInt(m[1], 10) < 7 ? 'old' : 'new';
      else if (/Android/.test(ua)) kind = 'unk';
      else return;
      var root = document.documentElement;
      root.className += ' js phone ' + kind;
      function el(id) { return document.getElementById(id); }
      if (kind === 'old') {
        var v = 'Android ' + m[1] + '.' + (m[2] || '0');
        el('ver-mg').innerHTML = v;
        el('ver-fr').innerHTML = v;
        if (el('apk-ancien')) el('apk-ancien').className = 'here';
      }
      if (kind === 'new') {
        // navigator.platform names the processor most phone browsers run on;
        // armv8l is a 64-bit chip running 32-bit Android, which needs armv7.
        // Recent Chrome always says "Linux armv81", whatever the chip: then
        // only the universal file is sure to install.
        var p = (navigator.platform || '').toLowerCase(), abi = 'universal';
        if (p.indexOf('armv81') >= 0) abi = 'universal';
        else if (p.indexOf('aarch64') >= 0 || p.indexOf('arm64') >= 0) abi = 'arm64-v8a';
        else if (p.indexOf('arm') >= 0) abi = 'armeabi-v7a';
        else if (p.indexOf('x86_64') >= 0) abi = 'x86_64';
        else if (p.indexOf('i686') >= 0 || p.indexOf('x86') >= 0) abi = 'x86';
        if (!A[abi]) abi = 'universal';
        if (A[abi] && el('go-new')) {
          el('go-new').href = A[abi].u;
          el('sz-new').innerHTML = A[abi].z;
          el('apk-' + abi).className = 'here';
          if (abi !== 'universal' && el('lighter')) el('lighter').style.display = 'none';
        }
      }
      var links = document.getElementsByTagName('a');
      for (var i = 0; i < links.length; i++) {
        if (links[i].className === 'all-btn') links[i].onclick = function () { root.className += ' all'; };
      }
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
  const sizeOf = name => {
    const file = path.join(path.dirname(SUMS_PATH), name);
    return fs.existsSync(file) ? fs.statSync(file).size : 0;
  };
  apks.forEach(a => {
    a.size = sizeOf(a.name);
  });
  if (ancien) ancien.size = sizeOf(ancien.name);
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
