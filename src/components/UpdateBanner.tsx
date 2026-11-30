import { dismissUpdateError, downloadAndInstall, snoozeUpdate, useUpdateState } from '../lib/update';

/**
 * Offers a newer version of the Android app and shows the download. It renders
 * nothing on the website, where the state never leaves "idle".
 */
export function UpdateBanner() {
  const state = useUpdateState();

  if (state.phase === 'available' && !state.snoozed) {
    return (
      <section className="update" aria-label="App update">
        <p className="update-text" role="status">
          <strong>Update available</strong>
          <span>Version {state.release.version} is ready to install.</span>
        </p>
        <div className="update-actions">
          <button type="button" className="btn btn-primary" onClick={() => void downloadAndInstall(state.release)}>
            Update
          </button>
          <button type="button" className="btn btn-quiet" onClick={snoozeUpdate}>
            Later
          </button>
        </div>
      </section>
    );
  }

  if (state.phase === 'downloading') {
    const percent = state.fraction === null ? null : Math.round(state.fraction * 100);
    return (
      <section className="update" aria-label="App update">
        <p className="update-text" role="status">
          <strong>Downloading update</strong>
          <span>{percent === null ? `Version ${state.release.version}` : `Version ${state.release.version} · ${percent}%`}</span>
        </p>
        {/* No value means "busy, size not known yet". */}
        <progress className="update-progress" aria-label="Download progress" value={state.fraction ?? undefined} />
      </section>
    );
  }

  if (state.phase === 'installing') {
    return (
      <section className="update" aria-label="App update">
        <p className="update-text" role="status">
          <strong>Confirm the update</strong>
          <span>Android asks you to confirm. If nothing opened, tap Update again.</span>
        </p>
        <div className="update-actions">
          <button type="button" className="btn" onClick={() => void downloadAndInstall(state.release)}>
            Update again
          </button>
        </div>
      </section>
    );
  }

  if (state.phase === 'error') {
    const { release } = state;
    return (
      <section className="update is-error" aria-label="App update">
        <p className="update-text" role="alert">
          <strong>Update problem</strong>
          <span>{state.message}</span>
        </p>
        <div className="update-actions">
          {release && (
            <button type="button" className="btn btn-primary" onClick={() => void downloadAndInstall(release)}>
              Try again
            </button>
          )}
          <button type="button" className="btn btn-quiet" onClick={dismissUpdateError}>
            Close
          </button>
        </div>
      </section>
    );
  }

  return null;
}
