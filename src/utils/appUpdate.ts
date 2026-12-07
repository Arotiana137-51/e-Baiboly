import AsyncStorage from '@react-native-async-storage/async-storage';
import {Linking, NativeModules, Platform} from 'react-native';
import {isOnline} from './appReview';
import {installedVersionCode, isDirectBuild, SITE_DOWNLOAD_URL, SITE_LATEST_URL} from './distribution';

// Android only: Google Play says whether an update is waiting for this phone
// (AppUpdateModule, Play In-App Updates), and the app offers to open the
// store page, where the update goes the usual way. iOS updates apps by itself
// and has no such call. Like the review prompt, it only answers on a copy
// installed from Play: a sideloaded build never sees an update.
//
// A copy installed from the official site (isDirectBuild) asks the site
// instead: docs/download/latest.json names the newest versionCode, and
// "update" opens the download page.

const ANSWERED_KEY = 'appUpdate.answered';
const DAY_MS = 24 * 60 * 60 * 1000;
export const ASK_AGAIN_DAYS = 3;
const STORE_ID = 'com.ebaiboly.app';

export type UpdateAnswer = {versionCode: number; at: number};

// Once answered (later, or off to the store without updating), the same
// version isn't offered again for a few days; a newer one is offered at once.
export const shouldOffer = (
  available: number | null,
  answered: UpdateAnswer | null,
  now: number,
): boolean =>
  available !== null &&
  !(answered && answered.versionCode === available && now - answered.at < ASK_AGAIN_DAYS * DAY_MS);

/**
 * The versionCode latest.json offers, when it is newer than the installed one.
 * Anything malformed reads as "no update": a broken file must never nag.
 */
export const siteVersionCode = (latest: unknown, installed: number | null): number | null => {
  if (installed === null || typeof latest !== 'object' || latest === null) return null;
  const code: unknown = (latest as {versionCode?: unknown}).versionCode;
  return typeof code === 'number' && Number.isInteger(code) && code > installed ? code : null;
};

const SITE_TIMEOUT_MS = 10_000;

const askSite = async (): Promise<number | null> => {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), SITE_TIMEOUT_MS);
  try {
    const res = await fetch(SITE_LATEST_URL, {
      signal: controller.signal,
      headers: {'Cache-Control': 'no-cache'},
    });
    return res.ok ? siteVersionCode(await res.json(), installedVersionCode()) : null;
  } finally {
    clearTimeout(timer);
  }
};

const askPlay = async (): Promise<number | null> =>
  (await NativeModules.AppUpdate?.availableVersion?.()) ?? null;

const check = async (): Promise<number | null> => {
  try {
    if (!(await isOnline())) return null;
    const available = await (isDirectBuild() ? askSite() : askPlay());
    if (available === null) return null;
    const raw = await AsyncStorage.getItem(ANSWERED_KEY);
    return shouldOffer(available, raw ? JSON.parse(raw) : null, Date.now()) ? available : null;
  } catch {
    // An update prompt is never worth an error.
    return null;
  }
};

let inFlight: Promise<number | null> | null = null;

/** The versionCode to offer, or null: none waiting, offline, iOS, or asked lately. */
export const updateToOffer = (): Promise<number | null> => {
  if (Platform.OS !== 'android') return Promise.resolve(null);
  // NetInfo often fires twice at start-up: the second caller gets the same
  // answer, not a null it would read as "no update".
  if (!inFlight) {
    inFlight = check().finally(() => {
      inFlight = null;
    });
  }
  return inFlight;
};

export const rememberUpdateAnswer = (versionCode: number) =>
  AsyncStorage.setItem(ANSWERED_KEY, JSON.stringify({versionCode, at: Date.now()} satisfies UpdateAnswer)).catch(
    () => {},
  );

// The Play Store app, or the web page where it isn't installed. A site copy
// goes to the site's download page, which picks the APK for this phone.
export const openStorePage = () =>
  isDirectBuild()
    ? Linking.openURL(SITE_DOWNLOAD_URL).catch(() => {})
    : Linking.openURL(`market://details?id=${STORE_ID}`).catch(() =>
    Linking.openURL(`https://play.google.com/store/apps/details?id=${STORE_ID}`),
  );
