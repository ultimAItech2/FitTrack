import { useEffect, useRef, useState } from 'react';
import { Icon } from '../components/Icon';
import { ConfirmSheet } from '../components/Sheet';
import { sessionTrained } from '../lib/analysis';
import { BackupError, parseBackup, serialize } from '../lib/backup';
import { isNative, shareBackup } from '../lib/native';
import { useStore } from '../lib/store';
import { checkForUpdate, downloadAndInstall, installedVersion, useUpdateState } from '../lib/update';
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

/** Installed version and a manual update check. Only shown inside the Android app. */
function AppVersionCard() {
  const update = useUpdateState();
  const [installed, setInstalled] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    void installedVersion()
      .then((v) => {
        if (!cancelled) setInstalled(v);
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, []);

  const busy = update.phase === 'checking' || update.phase === 'downloading' || update.phase === 'installing';
  return (
    <section className="card">
      <h2 className="card-title">App version</h2>
      <p className="card-note" role="status">
        {installed ? `Version ${installed} is installed. ` : ''}
        {update.phase === 'checking' && 'Checking for updates…'}
        {update.phase === 'current' && 'You have the latest version.'}
        {update.phase === 'available' && `Version ${update.release.version} is available.`}
        {update.phase === 'downloading' &&
          (update.fraction === null
            ? 'Downloading the update…'
            : `Downloading the update… ${Math.round(update.fraction * 100)}%`)}
        {update.phase === 'installing' && 'Confirm the update in Android’s prompt.'}
        {update.phase === 'error' && update.message}
      </p>
      {update.phase === 'downloading' && (
        <progress className="update-progress" aria-label="Download progress" value={update.fraction ?? undefined} />
      )}
      {update.phase === 'available' ? (
        <button type="button" className="btn btn-primary" onClick={() => void downloadAndInstall(update.release)}>
          Update to {update.release.version}
        </button>
      ) : (
        <button type="button" className="btn" disabled={busy} onClick={() => void checkForUpdate(true)}>
          Check for updates
        </button>
      )}
    </section>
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
        <p className="card-note">Removes your plan and every logged workout from this device.</p>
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
          message="Your plan and all logged workouts will be removed from this device. This cannot be undone. Export a backup first if you might want them back."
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
