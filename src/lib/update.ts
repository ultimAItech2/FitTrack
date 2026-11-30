// In-app updates for the Android app. The website updates itself through its
// service worker and never runs any of this.
//
// Flow: ask GitHub for the latest release -> compare with the installed
// version -> on request, download the APK into the app's private cache and
// hand it to Android's installer, which asks the user to confirm.
import { registerPlugin } from '@capacitor/core';
import { useSyncExternalStore } from 'react';
import { isNative } from './native';

const REPO = 'ultimAItech2/FitTrack';
const LATEST_RELEASE_API = `https://api.github.com/repos/${REPO}/releases/latest`;
const DOWNLOAD_PREFIX = `https://github.com/${REPO}/releases/download/`.toLowerCase();
const APK_ASSET = 'FitTrack.apk';
const STORAGE_KEY = 'fittrack:update';

/** Automatic checks happen at most this often. */
export const CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000;
/** "Later" hides the offer for this long, or until an even newer version appears. */
export const SNOOZE_MS = 24 * 60 * 60 * 1000;

export interface Release {
  /** Dotted version, e.g. "1.0.7". */
  version: string;
  url: string;
}

interface Persisted {
  checkedAt?: number;
  dismissed?: { version: string; at: number };
}

// ---------- Pure helpers (unit tested) ----------

/** "android-v1.0.7" or "1.0.7" -> [1, 0, 7]. Null when it is not a version. */
export function parseVersion(text: string): number[] | null {
  const match = /(\d+(?:\.\d+)*)\s*$/.exec(text.trim());
  if (!match) return null;
  return match[1].split('.').map(Number);
}

/** Positive when a is newer than b, negative when older, 0 when equal. */
export function compareVersions(a: number[], b: number[]): number {
  for (let i = 0; i < Math.max(a.length, b.length); i++) {
    const diff = (a[i] ?? 0) - (b[i] ?? 0);
    if (diff !== 0) return diff;
  }
  return 0;
}

export function isNewer(latest: string, installed: string): boolean {
  const a = parseVersion(latest);
  const b = parseVersion(installed);
  return a !== null && b !== null && compareVersions(a, b) > 0;
}

export function shouldCheck(checkedAt: number | undefined, now: number): boolean {
  return checkedAt === undefined || now < checkedAt || now - checkedAt >= CHECK_INTERVAL_MS;
}

export function isSnoozed(dismissed: Persisted['dismissed'], version: string, now: number): boolean {
  return dismissed !== undefined && dismissed.version === version && now >= dismissed.at && now - dismissed.at < SNOOZE_MS;
}

/** Reads GitHub's "latest release" answer. Only accepts an APK from this repository's releases. */
export function releaseFromApi(data: unknown): Release | null {
  if (typeof data !== 'object' || data === null) return null;
  const { tag_name: tag, assets } = data as { tag_name?: unknown; assets?: unknown };
  if (typeof tag !== 'string' || !Array.isArray(assets)) return null;
  const version = parseVersion(tag);
  const asset = assets.find(
    (a): a is { name: string; browser_download_url: string } =>
      typeof a === 'object' && a !== null && a.name === APK_ASSET && typeof a.browser_download_url === 'string',
  );
  if (!version || !asset || !asset.browser_download_url.toLowerCase().startsWith(DOWNLOAD_PREFIX)) return null;
  return { version: version.join('.'), url: asset.browser_download_url };
}

// ---------- State shared by the banner and the Settings page ----------

export type UpdateState =
  | { phase: 'idle' }
  | { phase: 'checking' }
  | { phase: 'current'; installed: string }
  | { phase: 'available'; installed: string; release: Release; snoozed: boolean }
  /** fraction is null until the download size is known. */
  | { phase: 'downloading'; release: Release; fraction: number | null }
  | { phase: 'installing'; release: Release }
  | { phase: 'error'; message: string; release?: Release };

let state: UpdateState = { phase: 'idle' };
const listeners = new Set<() => void>();

function setState(next: UpdateState) {
  state = next;
  listeners.forEach((listener) => listener());
}

const subscribe = (listener: () => void) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};

export function useUpdateState(): UpdateState {
  return useSyncExternalStore(subscribe, () => state);
}

function readPersisted(): Persisted {
  try {
    const raw: unknown = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '{}');
    return typeof raw === 'object' && raw !== null ? (raw as Persisted) : {};
  } catch {
    return {};
  }
}

function writePersisted(patch: Persisted) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...readPersisted(), ...patch }));
  } catch {
    /* storage unavailable: the check simply runs again next time */
  }
}

// ---------- Native side ----------

interface ApkInstallerPlugin {
  install(options: { path: string }): Promise<void>;
}
const ApkInstaller = registerPlugin<ApkInstallerPlugin>('ApkInstaller');

export async function installedVersion(): Promise<string> {
  const { App } = await import('@capacitor/app');
  return (await App.getInfo()).version;
}

/**
 * Looks for a newer version. The automatic check on start is throttled; a
 * manual check (force) always asks GitHub and reports problems.
 */
export async function checkForUpdate(force = false): Promise<void> {
  if (!isNative || state.phase === 'checking' || state.phase === 'downloading' || state.phase === 'installing') return;
  const now = Date.now();
  const persisted = readPersisted();
  if (!force && !shouldCheck(persisted.checkedAt, now)) return;

  setState({ phase: 'checking' });
  try {
    const installed = await installedVersion();
    const response = await fetch(LATEST_RELEASE_API, {
      headers: { Accept: 'application/vnd.github+json' },
      cache: 'no-store',
    });
    if (!response.ok) throw new Error(`GitHub answered ${response.status}`);
    const release = releaseFromApi(await response.json());
    writePersisted({ checkedAt: now });
    if (release && isNewer(release.version, installed)) {
      // A manual check always shows the offer, even after "Later".
      const snoozed = !force && isSnoozed(persisted.dismissed, release.version, now);
      setState({ phase: 'available', installed, release, snoozed });
    } else {
      setState({ phase: 'current', installed });
    }
  } catch {
    // Being offline at start is normal; only a manual check reports it.
    setState(force ? { phase: 'error', message: 'Could not check for updates. Are you online?' } : { phase: 'idle' });
  }
}

/** "Later": hide the offer for a day, or until a newer version than this one appears. */
export function snoozeUpdate(): void {
  if (state.phase !== 'available') return;
  writePersisted({ dismissed: { version: state.release.version, at: Date.now() } });
  setState({ ...state, snoozed: true });
}

export function dismissUpdateError(): void {
  if (state.phase === 'error') setState({ phase: 'idle' });
}

/** Downloads the release and opens Android's installer. */
export async function downloadAndInstall(release: Release): Promise<void> {
  // Allowed again from "installing": the user may have cancelled Android's prompt.
  if (!isNative || state.phase === 'downloading') return;
  setState({ phase: 'downloading', release, fraction: null });
  try {
    const [{ Filesystem, Directory }, { FileTransfer }] = await Promise.all([
      import('@capacitor/filesystem'),
      import('@capacitor/file-transfer'),
    ]);

    // Clear earlier downloads so the cache holds at most one update file.
    const fileName = `FitTrack-${release.version}.apk`;
    try {
      const { files } = await Filesystem.readdir({ path: '', directory: Directory.Cache });
      await Promise.all(
        files
          .filter((f) => /^FitTrack-.*\.apk$/.test(f.name))
          .map((f) => Filesystem.deleteFile({ path: f.name, directory: Directory.Cache })),
      );
    } catch {
      /* nothing to clear */
    }

    const { uri } = await Filesystem.getUri({ path: fileName, directory: Directory.Cache });
    const progress = await FileTransfer.addListener('progress', (event) => {
      if (state.phase !== 'downloading') return;
      const known = event.lengthComputable && event.contentLength > 0;
      setState({ phase: 'downloading', release, fraction: known ? Math.min(1, event.bytes / event.contentLength) : null });
    });
    try {
      await FileTransfer.downloadFile({ url: release.url, path: uri, progress: true });
    } finally {
      void progress.remove();
    }

    setState({ phase: 'installing', release });
    await ApkInstaller.install({ path: uri });
  } catch {
    setState({
      phase: 'error',
      release,
      message: 'The update could not be downloaded. Check your connection and try again.',
    });
  }
}
