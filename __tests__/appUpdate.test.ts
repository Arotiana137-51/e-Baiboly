import {NativeModules, Platform} from 'react-native';
import {Linking} from 'react-native';
import {ASK_AGAIN_DAYS, openStorePage, shouldOffer, siteVersionCode, updateToOffer} from '../src/utils/appUpdate';
import {SITE_DOWNLOAD_URL, SITE_LATEST_URL} from '../src/utils/distribution';

jest.mock('../src/utils/appReview', () => ({isOnline: () => Promise.resolve(true)}));

const DAY = 24 * 60 * 60 * 1000;
const now = 100 * DAY;

describe('update prompt', () => {
  it('offers a waiting update nobody has answered yet', () => {
    expect(shouldOffer(31, null, now)).toBe(true);
  });

  it('offers nothing when Play has no update', () => {
    expect(shouldOffer(null, null, now)).toBe(false);
  });

  it('leaves the same version alone for a few days after an answer, then asks again', () => {
    const answered = {versionCode: 31, at: now - (ASK_AGAIN_DAYS - 1) * DAY};
    expect(shouldOffer(31, answered, now)).toBe(false);
    expect(shouldOffer(31, answered, now + 2 * DAY)).toBe(true);
  });

  it('offers a newer version at once, even right after answering the last one', () => {
    expect(shouldOffer(32, {versionCode: 31, at: now - DAY}, now)).toBe(true);
  });

  it('gives a second caller the same answer while Play is still being asked', async () => {
    jest.replaceProperty(Platform, 'OS', 'android');
    const availableVersion = jest.fn(() => Promise.resolve(31));
    NativeModules.AppUpdate = {availableVersion};
    expect(await Promise.all([updateToOffer(), updateToOffer()])).toEqual([31, 31]);
    expect(availableVersion).toHaveBeenCalledTimes(1);
  });

  describe('copy installed from the official site', () => {
    afterEach(() => {
      jest.restoreAllMocks();
      delete NativeModules.AppUpdate;
    });

    it('reads a newer versionCode from latest.json', () => {
      expect(siteVersionCode({versionCode: 33, versionName: '1.4.6'}, 32)).toBe(33);
    });

    it('offers nothing for the same or an older version, or a broken file', () => {
      expect(siteVersionCode({versionCode: 32}, 32)).toBeNull();
      expect(siteVersionCode({versionCode: 31}, 32)).toBeNull();
      expect(siteVersionCode({versionCode: '33'}, 32)).toBeNull();
      expect(siteVersionCode(null, 32)).toBeNull();
      expect(siteVersionCode('<html>', 32)).toBeNull();
      expect(siteVersionCode({versionCode: 33}, null)).toBeNull();
    });

    it('asks the site, never Play', async () => {
      jest.replaceProperty(Platform, 'OS', 'android');
      const availableVersion = jest.fn(() => Promise.resolve(40));
      NativeModules.AppUpdate = {distribution: 'direct', versionCode: 32, availableVersion};
      const fetchMock = jest
        .spyOn(global, 'fetch')
        .mockResolvedValue({ok: true, json: () => Promise.resolve({versionCode: 33})} as Response);
      expect(await updateToOffer()).toBe(33);
      expect(fetchMock.mock.calls[0][0]).toBe(SITE_LATEST_URL);
      expect(availableVersion).not.toHaveBeenCalled();
    });

    it('sends "update" to the download page, not the Play listing', async () => {
      jest.replaceProperty(Platform, 'OS', 'android');
      NativeModules.AppUpdate = {distribution: 'direct', versionCode: 32};
      const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValue(true);
      await openStorePage();
      expect(openURL).toHaveBeenCalledWith(SITE_DOWNLOAD_URL);
    });
  });
});
