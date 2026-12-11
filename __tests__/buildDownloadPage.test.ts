// The download page and latest.json are what old phones and the site copy of
// the app read: a wrong link or a prompt to nothing must not slip through.
const {versionCodeFromGradle, parseSums, parseAncien, buildLatest, renderPage} = require('../scripts/buildDownloadPage');
const {siteVersionCode} = require('../src/utils/appUpdate');

const HASH = 'a'.repeat(64);
const sums = ['arm64', 'armv7', 'universel', 'x86', 'x86_64']
  .map(l => `${HASH}  e-Baiboly-1.4.6-${l}.apk`)
  .join('\n');

describe('buildDownloadPage', () => {
  it('reads versionCode from build.gradle', () => {
    expect(versionCodeFromGradle('  defaultConfig {\n        versionCode 33\n')).toBe(33);
  });

  it('lists every APK of this version, in ABI order, and nothing else', () => {
    const apks = parseSums(`${sums}\n${HASH}  e-Baiboly-1.4.5-arm64.apk\nnoise`, '1.4.6');
    expect(apks.map((a: {abi: string}) => a.abi)).toEqual([
      'armeabi-v7a',
      'arm64-v8a',
      'x86',
      'x86_64',
      'universal',
    ]);
  });

  it('points latest.json at the GitHub Release, and the app reads it', () => {
    const latest = buildLatest({version: '1.4.6', versionCode: 33, apks: parseSums(sums, '1.4.6')});
    expect(latest.apks[0].url).toBe(
      'https://github.com/arotiana137-51/e-Baiboly/releases/download/v1.4.6/e-Baiboly-1.4.6-armv7.apk',
    );
    expect(siteVersionCode(latest, 32)).toBe(33);
  });

  it('offers no update while no APK is published', () => {
    const latest = buildLatest({version: '1.4.6', versionCode: 33, apks: []});
    expect(siteVersionCode(latest, 32)).toBeNull();
    expect(renderPage({version: '1.4.6', apks: [], certSha256: ''})).not.toContain('releases/download');
  });

  it('offers the Ancien app only once its APK is published', () => {
    const withAncien = `${sums}\n${HASH}  e-Baiboly-1.4.6-finday-taloha.apk\n${HASH}  e-Baiboly-1.4.5-finday-taloha.apk`;
    const ancien = parseAncien(withAncien, '1.4.6');
    expect(ancien).toEqual({name: 'e-Baiboly-1.4.6-finday-taloha.apk', sha256: HASH});
    expect(parseAncien(sums, '1.4.6')).toBeNull();
    // Updates.java reads ancien.versionCode.
    const latest = buildLatest({version: '1.4.6', versionCode: 33, apks: parseSums(sums, '1.4.6'), ancien});
    expect(latest.ancien.versionCode).toBe(33);
    expect(latest.ancien.url).toBe(
      'https://github.com/arotiana137-51/e-Baiboly/releases/download/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk',
    );
    expect(buildLatest({version: '1.4.6', versionCode: 33, apks: []}).ancien).toBeNull();
    const page = renderPage({version: '1.4.6', apks: [], ancien, certSha256: ''});
    expect(page).toContain('id="apk-ancien"');
    expect(page).not.toContain('en préparation');
    expect(renderPage({version: '1.4.6', apks: [], certSha256: ''})).toContain('en préparation');
  });

  it('keeps the page script to syntax old Android browsers run', () => {
    const html = renderPage({
      version: '1.4.6',
      apks: parseSums(sums, '1.4.6'),
      ancien: {name: 'e-Baiboly-1.4.6-finday-taloha.apk', sha256: HASH},
      certSha256: '',
    });
    const script = /<script>([\s\S]*)<\/script>/.exec(html)?.[1] ?? '';
    expect(script).not.toMatch(/\blet\b|\bconst\b|`|=>/);
    // Compiles it without running it.
    expect(() => new (require('vm').Script)(script)).not.toThrow();
    expect(html).toContain('id="apk-universal"');
  });
});
