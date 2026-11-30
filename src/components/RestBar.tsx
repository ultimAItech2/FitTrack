import { useEffect, useState } from 'react';
import { formatClock, useRestTimer } from '../lib/rest';
import { Icon } from './Icon';

const STEP_SECONDS = 15;

/** The running rest timer. It sits above the tab bar on every screen until it is stopped. */
export function RestBar() {
  const { rest, add, stop } = useRestTimer();
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (!rest) return;
    setNow(Date.now());
    const tick = setInterval(() => setNow(Date.now()), 250);
    return () => clearInterval(tick);
  }, [rest]);

  if (!rest) return null;

  const left = Math.ceil((rest.endsAt - now) / 1000);
  const over = left <= 0;

  return (
    <aside className={`rest${over ? ' is-over' : ''}`} aria-label="Rest timer">
      {!over && (
        <progress className="rest-progress" max={rest.total} value={Math.max(0, rest.endsAt - now) / 1000} aria-label="Rest remaining" />
      )}
      <div className="rest-row">
        <div className="rest-main">
          <span className="rest-time" role="timer" aria-label={over ? 'Time since the rest ended' : 'Rest time left'}>
            {over ? `+${formatClock(-left)}` : formatClock(left)}
          </span>
          <span className="rest-label">
            {over ? 'Rest over' : 'Rest'} · {rest.label}
          </span>
        </div>
        {!over && (
          <button type="button" className="chip-btn" onClick={() => add(STEP_SECONDS)} aria-label={`Add ${STEP_SECONDS} seconds`}>
            +{STEP_SECONDS} s
          </button>
        )}
        <button type="button" className="icon-btn" onClick={stop} aria-label={over ? 'Dismiss rest timer' : 'Stop rest timer'}>
          <Icon name="close" />
        </button>
      </div>
      {/* Announced once when the rest ends; the ticking time itself is not read out. */}
      <span className="sr-only" role="status">
        {over ? 'Rest over' : ''}
      </span>
    </aside>
  );
}
