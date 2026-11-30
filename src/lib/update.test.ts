import { describe, expect, it } from 'vitest';
import {
  CHECK_INTERVAL_MS,
  compareVersions,
  isNewer,
  isSnoozed,
  parseVersion,
  releaseFromApi,
  shouldCheck,
  SNOOZE_MS,
} from './update';

describe('versions', () => {
  it('parses release tags and plain versions', () => {
    expect(parseVersion('android-v1.0.7')).toEqual([1, 0, 7]);
    expect(parseVersion('1.0.12')).toEqual([1, 0, 12]);
    expect(parseVersion(' 2.1 ')).toEqual([2, 1]);
    expect(parseVersion('latest')).toBeNull();
    expect(parseVersion('')).toBeNull();
  });

  it('compares numerically, not as text', () => {
    expect(compareVersions([1, 0, 10], [1, 0, 9])).toBeGreaterThan(0);
    expect(compareVersions([1, 0, 9], [1, 0, 10])).toBeLessThan(0);
    expect(compareVersions([1, 1], [1, 0, 99])).toBeGreaterThan(0);
    expect(compareVersions([1, 0], [1, 0, 0])).toBe(0);
  });

  it('only offers strictly newer versions', () => {
    expect(isNewer('android-v1.0.7', '1.0.6')).toBe(true);
    expect(isNewer('android-v1.0.10', '1.0.9')).toBe(true);
    expect(isNewer('android-v1.0.6', '1.0.6')).toBe(false);
    expect(isNewer('android-v1.0.5', '1.0.6')).toBe(false);
    expect(isNewer('nonsense', '1.0.6')).toBe(false);
    expect(isNewer('android-v1.0.7', 'unknown')).toBe(false);
  });
});

describe('throttling', () => {
  const now = 1_800_000_000_000;

  it('checks on first run and after the interval', () => {
    expect(shouldCheck(undefined, now)).toBe(true);
    expect(shouldCheck(now - CHECK_INTERVAL_MS + 1, now)).toBe(false);
    expect(shouldCheck(now - CHECK_INTERVAL_MS, now)).toBe(true);
  });

  it('checks again if the clock went backwards', () => {
    expect(shouldCheck(now + 60_000, now)).toBe(true);
  });

  it('snoozes one version for a day', () => {
    const dismissed = { version: '1.0.7', at: now - 1000 };
    expect(isSnoozed(dismissed, '1.0.7', now)).toBe(true);
    expect(isSnoozed(dismissed, '1.0.8', now)).toBe(false); // a newer version shows again
    expect(isSnoozed({ version: '1.0.7', at: now - SNOOZE_MS }, '1.0.7', now)).toBe(false);
    expect(isSnoozed(undefined, '1.0.7', now)).toBe(false);
  });
});

describe('releaseFromApi', () => {
  const asset = (url: string, name = 'FitTrack.apk') => ({ name, browser_download_url: url });
  const good = 'https://github.com/ultimAItech2/FitTrack/releases/download/android-v1.0.7/FitTrack.apk';

  it('reads version and download address', () => {
    expect(releaseFromApi({ tag_name: 'android-v1.0.7', assets: [asset(good)] })).toEqual({ version: '1.0.7', url: good });
  });

  it('ignores releases without the APK', () => {
    expect(releaseFromApi({ tag_name: 'android-v1.0.7', assets: [] })).toBeNull();
    expect(releaseFromApi({ tag_name: 'android-v1.0.7', assets: [asset(good, 'notes.txt')] })).toBeNull();
  });

  it('refuses downloads from anywhere but this repository', () => {
    const elsewhere = 'https://example.com/ultimAItech2/FitTrack/releases/download/android-v1.0.7/FitTrack.apk';
    const otherRepo = 'https://github.com/someone/else/releases/download/android-v1.0.7/FitTrack.apk';
    expect(releaseFromApi({ tag_name: 'android-v1.0.7', assets: [asset(elsewhere)] })).toBeNull();
    expect(releaseFromApi({ tag_name: 'android-v1.0.7', assets: [asset(otherRepo)] })).toBeNull();
  });

  it('copes with unexpected answers', () => {
    expect(releaseFromApi(null)).toBeNull();
    expect(releaseFromApi({ message: 'Not Found' })).toBeNull();
    expect(releaseFromApi({ tag_name: 'weekly', assets: [asset(good)] })).toBeNull();
  });
});
