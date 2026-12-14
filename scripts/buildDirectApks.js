#!/usr/bin/env node
/**
 * Builds the APKs offered on the official site (GitHub Releases), for phones
 * where Google Play is missing or no longer opens. Android 7.0+ only: older
 * phones get a separate app made for them, with every feature (android-legacy/).
 *
 *   yarn build:direct              # gradle assembleRelease -Pdistribution=direct
 *   yarn build:direct --skip-gradle  # only collect APKs already built
 *   yarn build:direct --ancien     # also the app for old phones (Android 1.6 to 6.0),
 *                                  # after `yarn build:legacy-db`; only once
 *                                  # every row of docs/legacy-parity.md is ✔
 *
 * Needs android/keystore.properties (the upload key, as for a Play build) and
 * the prod databases (`yarn build:database` if the source data changed).
 *
 * Output, in dist/site/ (git-ignored):
 *   e-Baiboly-<version>-<abi>.apk   one per processor, plus -universel
 *   e-Baiboly-<version>-finday-taloha.apk  with --ancien, same upload key
 *   SHA256SUMS.txt                  `sha256sum -c` format, shown on the site
 */

const {spawnSync} = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const REPO_ROOT = path.resolve(__dirname, '..');
const ANDROID_DIR = path.join(REPO_ROOT, 'android');
const APK_DIR = path.join(ANDROID_DIR, 'app/build/outputs/apk/release');
const OUT_DIR = path.join(REPO_ROOT, 'dist/site');
const ANCIEN_DIR = path.join(REPO_ROOT, 'android-legacy');
const ANCIEN_APK = path.join(ANCIEN_DIR, 'app/build/outputs/apk/release/app-release.apk');

// Gradle's split outputs are app-<abi>-release.apk and app-universal-release.apk.
// The site names say which phone each one is for; the universal one is named
// in Malagasy because that is the page's first language.
const ABI_LABELS = {
  'armeabi-v7a': 'armv7',
  'arm64-v8a': 'arm64',
  x86: 'x86',
  x86_64: 'x86_64',
  universal: 'universel',
};

/** The ABI in a Gradle split APK's file name, or null for any other file. */
const abiOfGradleApk = fileName => {
  const match = /^app-(.+)-release\.apk$/.exec(fileName);
  return match && Object.prototype.hasOwnProperty.call(ABI_LABELS, match[1]) ? match[1] : null;
};

const siteApkName = (version, abi) => `e-Baiboly-${version}-${ABI_LABELS[abi]}.apk`;

// The app for old phones, not an old version: a separate app (com.ebaiboly.ancien)
// with every feature, that never replaces the Play copy. Named like the others,
// by the phone it is for ("finday taloha", as on the download page).
const ancienApkName = version => `e-Baiboly-${version}-finday-taloha.apk`;

const sha256 = filePath => crypto.createHash('sha256').update(fs.readFileSync(filePath)).digest('hex');

const runGradle = (cwd, args) => {
  // An explicit path: cmd may be set not to look in the current folder.
  const gradlew = process.platform === 'win32' ? '.\\gradlew.bat' : './gradlew';
  const result = spawnSync(gradlew, args, {
    cwd,
    stdio: 'inherit',
    shell: process.platform === 'win32',
  });
  if (result.status !== 0) {
    throw new Error(`gradle ${args.join(' ')} in ${path.relative(REPO_ROOT, cwd)} failed (exit ${result.status})`);
  }
};

const main = () => {
  const {version} = JSON.parse(fs.readFileSync(path.join(REPO_ROOT, 'package.json'), 'utf8'));
  const withAncien = process.argv.includes('--ancien');
  if (!process.argv.includes('--skip-gradle')) {
    runGradle(ANDROID_DIR, ['assembleRelease', '-Pdistribution=direct']);
    if (withAncien) runGradle(ANCIEN_DIR, ['assembleRelease']);
  }
  // Without android/keystore.properties Gradle writes app-release-unsigned.apk.
  if (withAncien && !fs.existsSync(ANCIEN_APK)) {
    throw new Error(`No signed Ancien APK at ${path.relative(REPO_ROOT, ANCIEN_APK)}: is android/keystore.properties there?`);
  }

  const built = fs.existsSync(APK_DIR) ? fs.readdirSync(APK_DIR).filter(abiOfGradleApk) : [];
  const missing = Object.keys(ABI_LABELS).filter(
    abi => !built.some(f => abiOfGradleApk(f) === abi),
  );
  if (missing.length) {
    throw new Error(`No APK for ${missing.join(', ')} in ${APK_DIR}. Was it built with -Pdistribution=direct?`);
  }

  fs.rmSync(OUT_DIR, {recursive: true, force: true});
  fs.mkdirSync(OUT_DIR, {recursive: true});
  const sums = built
    .map(file => {
      const name = siteApkName(version, abiOfGradleApk(file));
      const dest = path.join(OUT_DIR, name);
      fs.copyFileSync(path.join(APK_DIR, file), dest);
      return {name, hash: sha256(dest), size: fs.statSync(dest).size};
    })
    .sort((a, b) => a.name.localeCompare(b.name));
  if (withAncien) {
    const dest = path.join(OUT_DIR, ancienApkName(version));
    fs.copyFileSync(ANCIEN_APK, dest);
    sums.push({name: path.basename(dest), hash: sha256(dest), size: fs.statSync(dest).size});
  }

  fs.writeFileSync(
    path.join(OUT_DIR, 'SHA256SUMS.txt'),
    sums.map(s => `${s.hash}  ${s.name}`).join('\n') + '\n',
  );
  sums.forEach(s => console.log(`${s.name}  ${(s.size / 1048576).toFixed(1)} MB  ${s.hash}`));
  console.log(`\nSite APKs for ${version} are in ${path.relative(REPO_ROOT, OUT_DIR)}/`);
};

if (require.main === module) {
  try {
    main();
  } catch (e) {
    console.error(`build:direct: ${e.message}`);
    process.exit(1);
  }
}

module.exports = {ABI_LABELS, abiOfGradleApk, siteApkName, ancienApkName};
