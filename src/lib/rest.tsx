import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { isNative, NativeRestTimer } from './native';
import { playRestOver, primeSound } from './sound';
import { useStore } from './store';

export interface Rest {
  /** Clock time (ms) at which the rest is over. A clock time survives the app being in the background. */
  endsAt: number;
  /** Full length in seconds, including any time added. */
  total: number;
  /** What the rest follows, usually the exercise name. */
  label: string;
}

interface RestTimer {
  rest: Rest | null;
  start: (seconds: number, label: string) => void;
  /** Lengthens (or with a negative number shortens) the running rest. */
  add: (seconds: number) => void;
  stop: () => void;
}

const RestContext = createContext<RestTimer | null>(null);

let askedForNotifications = false;

/** The first rest in the Android app asks for notifications, which the lock screen needs. */
async function askForNotificationsOnce() {
  if (askedForNotifications) return;
  askedForNotifications = true;
  try {
    const status = await NativeRestTimer.status();
    if (status.notifications === 'prompt') await NativeRestTimer.requestNotifications();
  } catch {
    /* not critical: the timer works in the app either way */
  }
}

/** A finished timer stays visible this long, counting up, before it goes away by itself. */
export const OVERTIME_MS = 5 * 60_000;
/** Coming back to the app later than this after the end does not sound the alert any more. */
const ALERT_WINDOW_MS = 3000;

/** How long the rest between sets of an exercise is. 0 means no timer. */
export function restFor(exercise: { restSeconds?: number }, defaultSeconds: number): number {
  return exercise.restSeconds ?? defaultSeconds;
}

/** "1:30" */
export function formatClock(seconds: number): string {
  const s = Math.max(0, Math.round(seconds));
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
}

export function RestTimerProvider({ children }: { children: ReactNode }) {
  const { state } = useStore();
  const sound = state.settings.restSound;
  const [rest, setRest] = useState<Rest | null>(null);
  const alerted = useRef(false);

  const start = useCallback(
    (seconds: number, label: string) => {
      if (seconds <= 0) return;
      if (sound) primeSound();
      if (isNative) void askForNotificationsOnce();
      alerted.current = false;
      setRest({ endsAt: Date.now() + seconds * 1000, total: seconds, label });
    },
    [sound],
  );

  const add = useCallback((seconds: number) => {
    setRest((current) => {
      if (!current) return current;
      const endsAt = Math.max(Date.now(), current.endsAt) + seconds * 1000;
      if (endsAt <= Date.now()) return current;
      alerted.current = false;
      return { ...current, endsAt, total: Math.max(1, current.total + seconds) };
    });
  }, []);

  const stop = useCallback(() => setRest(null), []);

  // The end of the rest: a tone and a vibration, where the device offers them.
  // Timers are paused while the app is in the background, so the check also
  // runs when it comes back.
  useEffect(() => {
    if (!rest) return;
    let timer: ReturnType<typeof setTimeout> | undefined;
    const check = () => {
      clearTimeout(timer);
      const over = Date.now() - rest.endsAt;
      if (over < 0) {
        timer = setTimeout(check, -over);
        return;
      }
      if (!alerted.current) {
        alerted.current = true;
        if (over <= ALERT_WINDOW_MS) {
          if (sound) playRestOver();
          // In the Android app the lock-screen alarm vibrates; don't buzz twice.
          if (!isNative) {
            try {
              navigator.vibrate?.([200, 100, 200]);
            } catch {
              /* not available */
            }
          }
        }
      }
      if (over >= OVERTIME_MS) setRest(null);
      else timer = setTimeout(check, OVERTIME_MS - over);
    };
    check();
    document.addEventListener('visibilitychange', check);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', check);
    };
  }, [rest, sound]);

  // Android app: mirror the rest on the lock screen as a countdown notification,
  // with an alarm that vibrates at the end even while the app sleeps. Only a
  // rest that was running here is cancelled: after the app restarts, a
  // countdown still on the lock screen is left alone until it ends.
  const mirrored = useRef(false);
  useEffect(() => {
    if (!isNative) return;
    if (rest) {
      mirrored.current = true;
      NativeRestTimer.start({ endsAt: rest.endsAt, title: rest.label }).catch(() => undefined);
    } else if (mirrored.current) {
      mirrored.current = false;
      NativeRestTimer.cancel().catch(() => undefined);
    }
  }, [rest]);

  // Keep the screen on while a rest is counting down, so the phone does not
  // lock and silence the end of it. Not every browser offers this; without it
  // the timer still shows the right time when the phone is woken again.
  const endsAt = rest?.endsAt;
  useEffect(() => {
    if (endsAt === undefined || !('wakeLock' in navigator)) return;
    let lock: WakeLockSentinel | null = null;
    let cancelled = false;
    const acquire = () => {
      if (document.visibilityState !== 'visible' || Date.now() >= endsAt) return;
      navigator.wakeLock
        .request('screen')
        .then((sentinel) => {
          if (cancelled) void sentinel.release().catch(() => undefined);
          else lock = sentinel;
        })
        .catch(() => undefined);
    };
    const release = () => {
      void lock?.release().catch(() => undefined);
      lock = null;
    };
    acquire();
    // The browser drops the lock whenever the page is hidden.
    document.addEventListener('visibilitychange', acquire);
    const timer = setTimeout(release, Math.max(0, endsAt - Date.now()));
    return () => {
      cancelled = true;
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', acquire);
      release();
    };
  }, [endsAt]);

  const value = useMemo(() => ({ rest, start, add, stop }), [rest, start, add, stop]);
  return <RestContext.Provider value={value}>{children}</RestContext.Provider>;
}

export function useRestTimer(): RestTimer {
  const timer = useContext(RestContext);
  if (!timer) throw new Error('useRestTimer must be used inside RestTimerProvider');
  return timer;
}
