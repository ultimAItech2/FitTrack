// Everything that differs when the app runs inside the Android wrapper
// (Capacitor) instead of a browser.
import { Capacitor, registerPlugin, SystemBars, SystemBarsStyle } from '@capacitor/core';
import type { Theme } from './types';

export const isNative = Capacitor.isNativePlatform();

/**
 * Hands a backup file to the Android share sheet, where it can be saved to
 * Drive, Files or sent elsewhere. A WebView cannot download files the way a
 * browser does.
 */
export async function shareBackup(fileName: string, json: string): Promise<void> {
  const { Filesystem, Directory, Encoding } = await import('@capacitor/filesystem');
  const { Share } = await import('@capacitor/share');
  const { uri } = await Filesystem.writeFile({
    path: fileName,
    data: json,
    directory: Directory.Cache,
    encoding: Encoding.UTF8,
  });
  await Share.share({ title: fileName, files: [uri], dialogTitle: 'Save backup' });
}

/** Keeps the status bar icons readable when the app theme differs from the phone's. */
export function syncSystemBars(theme: Theme): void {
  if (!isNative) return;
  const style =
    theme === 'dark' ? SystemBarsStyle.Dark : theme === 'light' ? SystemBarsStyle.Light : SystemBarsStyle.Default;
  void SystemBars.setStyle({ style }).catch(() => undefined);
}

/** Android back button: close an open sheet, else go back, else leave the app. */
export async function initNative(): Promise<void> {
  if (!isNative) return;
  const { App } = await import('@capacitor/app');
  await App.addListener('backButton', ({ canGoBack }) => {
    const sheet = document.querySelector('dialog[open]');
    if (sheet) sheet.dispatchEvent(new Event('cancel', { cancelable: true }));
    else if (canGoBack) window.history.back();
    else void App.exitApp();
  });
}

export interface RestTimerStatus {
  /** "prompt": Android can still ask. "denied": only the system settings can change it. */
  notifications: 'granted' | 'prompt' | 'denied';
  /** Whether the end-of-rest vibration can come exactly on time. */
  exactAlarms: boolean;
  /** Android 16+: whether the countdown may show as a Live Update. Missing on older Android. */
  liveUpdates?: boolean;
}

/** The native rest timer: lock-screen countdown and end-of-rest vibration (Android app only). */
export interface RestTimerPlugin {
  start(options: { endsAt: number; title: string }): Promise<void>;
  cancel(): Promise<void>;
  status(): Promise<RestTimerStatus>;
  requestNotifications(): Promise<RestTimerStatus>;
  openNotificationSettings(): Promise<RestTimerStatus>;
  openExactAlarmSettings(): Promise<RestTimerStatus>;
}

export const NativeRestTimer = registerPlugin<RestTimerPlugin>('RestTimer');
