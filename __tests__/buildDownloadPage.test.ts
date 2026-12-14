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
    const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]);
    expect(scripts.length).toBe(2);
    scripts.forEach(script => {
      expect(script).not.toMatch(/\blet\b|\bconst\b|`|=>/);
      // Compiles it without running it.
      expect(() => new (require('vm').Script)(script)).not.toThrow();
    });
    expect(html).toContain('id="apk-universal"');
  });

  it('shows each phone only the file it needs, and a computer every file', () => {
    const html = renderPage({version: '1.4.6', apks: parseSums(sums, '1.4.6'), certSha256: ''});
    const script = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].pop()?.[1] ?? '';
    const run = (userAgent: string, platform = '', hash = '') => {
      const els: Record<string, {className: string; innerHTML: string; href: string; style: {display?: string}}> = {};
      const root = {className: ''};
      const document = {
        documentElement: root,
        getElementById: (id: string) =>
          html.includes(`id="${id}"`) ? (els[id] = els[id] || {className: '', innerHTML: '', href: '', style: {}}) : null,
        getElementsByTagName: () => [],
      };
      require('vm').runInNewContext(script, {navigator: {userAgent, platform}, location: {hash}, document});
      return {kind: root.className.trim(), els};
    };

    expect(run('Mozilla/5.0 (Windows NT 10.0; Win64; x64)').kind).toBe('');
    const recent = run('Mozilla/5.0 (Linux; Android 10; K) Chrome/131.0', 'Linux aarch64');
    expect(recent.kind).toBe('js phone new');
    expect(recent.els['go-new'].href).toMatch(/e-Baiboly-1\.4\.6-arm64\.apk$/);
    expect(recent.els['apk-arm64-v8a'].className).toBe('here');
    // Recent Chrome hides the chip behind a frozen "Linux armv81": only the universal file is safe.
    const frozen = run('Mozilla/5.0 (Linux; Android 10; K) Chrome/131.0', 'Linux armv81');
    expect(frozen.els['go-new'].href).toMatch(/e-Baiboly-1\.4\.6-universel\.apk$/);
    expect(run('Mozilla/5.0 (Linux; Android 9; SM-J400F) Chrome/90.0', 'Linux armv8l').els['go-new'].href).toMatch(/armv7\.apk$/);
    const old = run('Mozilla/5.0 (Linux; U; Android 4.4.2; fr-fr; SM-G530H) AppleWebKit/534.30');
    expect(old.kind).toBe('js phone old');
    expect(old.els['ver-mg'].innerHTML).toBe('Android 4.4');
    expect(run('Opera/9.80 (Android; Opera Mini/36.2.2254/119.132; U; mg) Presto/2.12').kind).toBe('js phone unk');
    expect(run('Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)').kind).toBe('js phone ios');
    expect(run('Mozilla/5.0 (Windows NT 10.0)', 'Win32', '#android-5').kind).toBe('js phone old');
  });

  it('counts the situations of "Teny ho anao" as the app does', () => {
    const src = require('fs').readFileSync(require('path').join(__dirname, '../src/constants/lifeSituations.ts'), 'utf8');
    const union = /export type SituationId =([^;]*);/.exec(src)?.[1] ?? '';
    const count = (union.match(/'[a-z]+'/g) ?? []).length;
    expect(renderPage({version: '1.4.6', apks: [], certSha256: ''})).toContain(`${count} toe-javatra`);
  });
});
