// The site APK names are what the download page links to and what
// SHA256SUMS.txt lists, so a Gradle output rename must not slip through.
const {ABI_LABELS, abiOfGradleApk, siteApkName, ancienApkName} = require('../scripts/buildDirectApks');

describe('buildDirectApks', () => {
  it('reads the ABI out of Gradle split APK names', () => {
    expect(abiOfGradleApk('app-arm64-v8a-release.apk')).toBe('arm64-v8a');
    expect(abiOfGradleApk('app-armeabi-v7a-release.apk')).toBe('armeabi-v7a');
    expect(abiOfGradleApk('app-x86_64-release.apk')).toBe('x86_64');
    expect(abiOfGradleApk('app-universal-release.apk')).toBe('universal');
  });

  it('ignores anything that is not a split release APK', () => {
    expect(abiOfGradleApk('app-release.apk')).toBeNull();
    expect(abiOfGradleApk('app-arm64-v8a-debug.apk')).toBeNull();
    expect(abiOfGradleApk('output-metadata.json')).toBeNull();
    expect(abiOfGradleApk('app-mips-release.apk')).toBeNull();
  });

  it('names site APKs by version and processor', () => {
    expect(siteApkName('1.4.5', 'arm64-v8a')).toBe('e-Baiboly-1.4.5-arm64.apk');
    expect(siteApkName('1.4.5', 'armeabi-v7a')).toBe('e-Baiboly-1.4.5-armv7.apk');
    expect(siteApkName('1.4.5', 'universal')).toBe('e-Baiboly-1.4.5-universel.apk');
    expect(ancienApkName('1.4.5')).toBe('e-Baiboly-1.4.5-finday-taloha.apk');
  });

  it('covers every ABI the Gradle build ships', () => {
    const gradle = require('fs').readFileSync(
      require('path').join(__dirname, '../android/app/build.gradle'),
      'utf8',
    );
    const shipped = /def shippedAbis = \[([^\]]+)\]/.exec(gradle)?.[1] ?? '';
    const abis = shipped.match(/"([^"]+)"/g)?.map((s: string) => s.slice(1, -1)) ?? [];
    expect(abis.length).toBeGreaterThan(0);
    expect(Object.keys(ABI_LABELS).sort()).toEqual([...abis, 'universal'].sort());
  });
});
