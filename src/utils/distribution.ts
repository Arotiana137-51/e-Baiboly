import {NativeModules, Platform} from 'react-native';

// Which channel this Android copy came from, set at build time by
// -Pdistribution in android/app/build.gradle and exposed by AppUpdateModule:
// "play" (Google Play) or "direct" (APK from the official site, for phones
// where Play is missing or no longer opens). iOS is always the App Store.

/** True on an APK installed from the official site rather than Google Play. */
export const isDirectBuild = (): boolean =>
  Platform.OS === 'android' && NativeModules.AppUpdate?.distribution === 'direct';

/** This copy's Android versionCode, or null where the native side doesn't say. */
export const installedVersionCode = (): number | null => {
  const code: unknown = NativeModules.AppUpdate?.versionCode;
  return typeof code === 'number' && Number.isInteger(code) ? code : null;
};

// Served by GitHub Pages from docs/download/ on main.
export const SITE_DOWNLOAD_URL = 'https://arotiana137-51.github.io/e-Baiboly/download/';
export const SITE_LATEST_URL = `${SITE_DOWNLOAD_URL}latest.json`;
