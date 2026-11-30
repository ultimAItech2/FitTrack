import { useEffect, useRef, useState } from 'react';
import { Icon } from '../components/Icon';
import { RestSelect } from '../components/RestSelect';
import { ConfirmSheet } from '../components/Sheet';
import { sessionTrained } from '../lib/analysis';
import { BackupError, parseBackup, serialize } from '../lib/backup';
import { isNative, NativeRestTimer, shareBackup, type RestTimerStatus } from '../lib/native';
import { useStore } from '../lib/store';
import type { AppState, Theme, Unit } from '../lib/types';

const UNITS: { id: Unit; label: string }[] = [
  { id: 'kg', label: 'Kilograms' },
  { id: 'lb', label: 'Pounds' },
];
const THEMES: { id: Theme; label: string }[] = [
  { id: 'system', label: 'Automatic' },
  { id: 'light', label: 'Light' },
  { id: 'dark', label: 'Dark' },
];

/** Installed version. Only shown inside the Android app, which Google Play keeps up to date. */
function AppVersionCard() {
  const [installed, setInstalled] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    void import('@capacitor/app')
      .then(({ App }) => App.getInfo())
      .then((info) => {
        if (!cancelled) setInstalled(info.version);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <section className="card">
      <h2 className="card-title">App version</h2>
      <p className="card-note">
        {installed ? `Version ${installed}. ` : ''}Updates come from the Google Play Store.
      </p>
    </section>
  );
}

/** Android app: whether the lock-screen countdown and the on-time vibration can work. */
function LockScreenStatus() {
  const [status, setStatus] = useState<RestTimerStatus | null>(null);

  useEffect(() => {
    let alive = true;
    const refresh = () => {
      if (document.visibilityState !== 'visible') return;
      NativeRestTimer.status()
        .then((s) => {
          if (alive) setStatus(s);
        })
        .catch(() => undefined);
    };
    refresh();
    // Coming back from Android's settings screens.
    document.addEventListener('visibilitychange', refresh);
    return () => {
      alive = false;
      document.removeEventListener('visibilitychange', refresh);
    };
  }, []);

  if (!status) return null;
  const run = (action: () => Promise<RestTimerStatus>) => {
    action()
      .then(setStatus)
      .catch(() => undefined);
  };

  return (
    <div className="lock-status">
      <p className="lock-line">
        <Icon name={status.notifications === 'granted' ? 'check' : 'info'} size={16} />
        <span>
          {status.notifications === 'granted'
            ? 'The countdown shows on the lock screen.'
            : 'Notifications are off, so the countdown can’t show on the lock screen.'}
        </span>
      </p>
      {status.notifications !== 'granted' && (
        <button
          type="button"
          className="btn"
          onClick={() =>
            run(() =>
              status.notifications === 'prompt'
                ? NativeRestTimer.requestNotifications()
                : NativeRestTimer.openNotificationSettings(),
            )
          }
        >
          Allow notifications
        </button>
      )}
      <p className="lock-line">
        <Icon name={status.exactAlarms ? 'check' : 'info'} size={16} />
        <span>
          {status.exactAlarms
            ? 'The vibration comes on time, also when the phone is locked.'
            : 'Without “Alarms & reminders”, Android may vibrate a little late when the phone is locked.'}
        </span>
      </p>
      {!status.exactAlarms && (
        <button type="button" className="btn" onClick={() => run(() => NativeRestTimer.openExactAlarmSettings())}>
          Allow alarms &amp; reminders
        </button>
      )}
    </div>
  );
}

const countWorkouts = (s: AppState) => Object.values(s.sessions).filter(sessionTrained).length;
const countExercises = (s: AppState) => s.plan.days.reduce((n, d) => n + d.exercises.length, 0);

export function SettingsPage() {
  const { state, dispatch } = useStore();
  const fileInput = useRef<HTMLInputElement>(null);
  const [pending, setPending] = useState<AppState | null>(null);
  const [confirmReset, setConfirmReset] = useState(false);
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);

  const exportBackup = async () => {
    const d = new Date();
    const stamp = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    const fileName = `fittrack-backup-${stamp}.json`;
    if (isNative) {
      try {
        await shareBackup(fileName, serialize(state));
        setMessage({ ok: true, text: 'Backup handed over. Check that it arrived where you sent it.' });
      } catch (err) {
        // Closing the share sheet without choosing anything also ends up here.
        const cancelled = err instanceof Error && /cancel/i.test(err.message);
        setMessage(cancelled ? null : { ok: false, text: 'The backup could not be shared.' });
      }
      return;
    }
    const blob = new Blob([serialize(state)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    setMessage({ ok: true, text: 'Backup file created. Keep it somewhere safe, for example in your cloud drive.' });
  };

  const readFile = async (file: File) => {
    try {
      setPending(parseBackup(await file.text()));
      setMessage(null);
    } catch (err) {
      setMessage({
        ok: false,
        text: err instanceof BackupError ? err.message : 'This file could not be read.',
      });
    }
  };

  return (
    <>
      <header className="page-head">
        <h1>Settings</h1>
      </header>

      <section className="card">
        <h2 className="card-title">Weight unit</h2>
        <div className="segmented" role="group" aria-label="Weight unit">
          {UNITS.map((u) => (
            <button
              key={u.id}
              type="button"
              aria-pressed={state.settings.unit === u.id}
              onClick={() => dispatch({ type: 'setSettings', settings: { unit: u.id } })}
            >
              {u.label}
            </button>
          ))}
        </div>
        <p className="card-note">Changes how weights are shown and entered. Your logged numbers are converted, not lost.</p>
      </section>

      <section className="card">
        <h2 className="card-title">Appearance</h2>
        <div className="segmented" role="group" aria-label="Appearance">
          {THEMES.map((t) => (
            <button
              key={t.id}
              type="button"
              aria-pressed={state.settings.theme === t.id}
              onClick={() => dispatch({ type: 'setSettings', settings: { theme: t.id } })}
            >
              {t.label}
            </button>
          ))}
        </div>
      </section>

      <section className="card">
        <h2 className="card-title">Rest timer</h2>
        <p className="card-note">
          Starts when you enter the reps of a set in this week's log, and counts down above the tab bar. An exercise can
          have its own time in the plan.
        </p>
        <div className="stack">
          <RestSelect
            label="Rest between sets"
            value={state.settings.restSeconds}
            onChange={(seconds) => dispatch({ type: 'setSettings', settings: { restSeconds: seconds ?? 0 } })}
          />
          <label className="check">
            <input
              type="checkbox"
              name="rest-sound"
              checked={state.settings.restSound}
              onChange={(e) => dispatch({ type: 'setSettings', settings: { restSound: e.target.checked } })}
            />
            <span>Play a short tone when the rest is over. The phone also vibrates where it can.</span>
          </label>
        </div>
        {isNative && <LockScreenStatus />}
      </section>

      <section className="card">
        <h2 className="card-title">Backup</h2>
        <p className="card-note">
          Your data lives only in this {isNative ? 'app' : 'browser'} on this device: {state.plan.days.length}{' '}
          {state.plan.days.length === 1 ? 'day' : 'days'}, {countExercises(state)} exercises, {countWorkouts(state)}{' '}
          logged workouts. Export a backup now and then, and use it to move to a new phone.
        </p>
        <div className="stack">
          <button type="button" className="btn" onClick={() => void exportBackup()}>
            <Icon name="download" size={18} />
            Export backup
          </button>
          <button type="button" className="btn" onClick={() => fileInput.current?.click()}>
            <Icon name="upload" size={18} />
            Import backup
          </button>
          <input
            ref={fileInput}
            type="file"
            accept={isNative ? undefined : 'application/json,.json'}
            hidden
            aria-label="Backup file"
            onChange={(e) => {
              const file = e.target.files?.[0];
              e.target.value = '';
              if (file) void readFile(file);
            }}
          />
        </div>
        {message && (
          <p className={`notice ${message.ok ? 'is-ok' : 'is-error'}`} role={message.ok ? 'status' : 'alert'}>
            <Icon name={message.ok ? 'check' : 'info'} size={16} />
            {message.text}
          </p>
        )}
      </section>

      {isNative && <AppVersionCard />}

      {!isNative && (
        <section className="card">
          <h2 className="card-title">Use it like an app</h2>
          <p className="card-note">
            Open the browser menu and choose “Add to Home Screen”. FitTrack then opens full screen, works without a
            connection, and the phone keeps its data for as long as the app stays installed.
          </p>
        </section>
      )}

      <section className="card">
        <h2 className="card-title">Delete everything</h2>
        <p className="card-note">Removes your plan, every logged workout and your body weight entries from this device.</p>
        <button type="button" className="btn btn-danger-quiet" onClick={() => setConfirmReset(true)}>
          <Icon name="trash" size={18} />
          Delete all data
        </button>
      </section>

      {pending && (
        <ConfirmSheet
          title="Replace your data?"
          message={`The backup contains ${pending.plan.days.length} ${pending.plan.days.length === 1 ? 'day' : 'days'}, ${countExercises(pending)} exercises and ${countWorkouts(pending)} logged workouts. It replaces everything currently on this device.`}
          confirmLabel="Replace with backup"
          onClose={() => setPending(null)}
          onConfirm={() => {
            dispatch({ type: 'replace', state: pending });
            setPending(null);
            setMessage({ ok: true, text: 'Backup imported.' });
          }}
        />
      )}

      {confirmReset && (
        <ConfirmSheet
          title="Delete all data?"
          message="Your plan, all logged workouts and your body weight entries will be removed from this device. This cannot be undone. Export a backup first if you might want them back."
          confirmLabel="Delete everything"
          onClose={() => setConfirmReset(false)}
          onConfirm={() => {
            dispatch({ type: 'reset' });
            setConfirmReset(false);
            setMessage({ ok: true, text: 'All data deleted.' });
          }}
        />
      )}
    </>
  );
}
