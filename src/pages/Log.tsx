import type { CSSProperties } from 'react';
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom';
import { Icon } from '../components/Icon';
import { DayLog } from './DayLog';
import { dayStatus } from '../lib/analysis';
import { useOpenDay } from '../lib/fold';
import { useCurrentWeek, useStore } from '../lib/store';
import { formatInt, toDisplay } from '../lib/units';
import { addWeeks, isWeekKey, relativeWeek, weekIndex, weekNumber, weekRange } from '../lib/weeks';

export function Log() {
  const params = useParams();
  const { state } = useStore();
  const currentWeek = useCurrentWeek();
  const navigate = useNavigate();
  const unit = state.settings.unit;
  // An old link to a single day (#/log/week/day) opens the week with that day unfolded.
  const { openId, toggle, save, headRef } = useOpenDay(params.dayId ?? null);

  if (params.weekKey !== undefined && !isWeekKey(params.weekKey)) return <Navigate to="/log" replace />;
  const weekKey = params.weekKey ?? currentWeek;
  const isCurrent = weekKey === currentWeek;
  const canGoForward = weekIndex(weekKey) < weekIndex(currentWeek);
  const go = (n: number) => {
    const target = addWeeks(weekKey, n);
    navigate(target === currentWeek ? '/log' : `/log/${target}`, { replace: true });
  };

  const days = state.plan.days;

  return (
    <>
      <header className="page-head">
        <h1>Log</h1>
        <p className="muted">Tap a day to log its sets. Everything is saved as you type.</p>
      </header>

      <div className="weekbar">
        <button type="button" className="icon-btn" onClick={() => go(-1)} aria-label="Previous week">
          <Icon name="back" />
        </button>
        <div className="weekbar-label" aria-live="polite">
          <strong>{relativeWeek(weekKey, currentWeek)}</strong>
          <span>
            Week {weekNumber(weekKey)} · {weekRange(weekKey)}
          </span>
        </div>
        <button type="button" className="icon-btn" onClick={() => go(1)} disabled={!canGoForward} aria-label="Next week">
          <Icon name="forward" />
        </button>
      </div>

      {days.length === 0 ? (
        <section className="empty">
          <div className="empty-mark">
            <Icon name="log" size={28} />
          </div>
          <h2>No plan yet</h2>
          <p>Create your training days first. They appear here every week, ready to fill in.</p>
          <Link viewTransition className="btn btn-primary" to="/plan">
            Create plan
          </Link>
        </section>
      ) : (
        <div className="row-list day-stack">
          {days.map((day, i) => {
            const st = dayStatus(state, weekKey, day);
            const empty = day.exercises.length === 0;
            // Position in the stack: each day sticks a little lower than the one before.
            const stackStyle = { '--i': i } as CSSProperties;
            const marker = (
              <span className={`status status-${st.status}`} aria-hidden="true">
                {st.status === 'done' ? <Icon name="check" size={18} /> : i + 1}
              </span>
            );
            if (empty) {
              return (
                <Link viewTransition key={day.id} className="row-card day-row is-disabled" style={stackStyle} to="/plan">
                  {marker}
                  <div className="row-main">
                    <span className="row-title">{day.name}</span>
                    <span className="row-sub">No exercises yet. Tap to add some.</span>
                  </div>
                  <Icon name="forward" size={18} />
                </Link>
              );
            }
            const isOpen = openId === day.id;
            const bodyId = `log-day-${day.id}`;
            return (
              <section key={day.id} className={`day-fold${isOpen ? ' is-open' : ''}`} style={stackStyle}>
                <h2 className="day-fold-head">
                  <button
                    type="button"
                    ref={headRef(day.id)}
                    className="row-card day-row"
                    aria-expanded={isOpen}
                    aria-controls={isOpen ? bodyId : undefined}
                    onClick={() => toggle(day.id)}
                  >
                    {marker}
                    <span className="row-main">
                      <span className="row-title">{day.name}</span>
                      <span className="row-sub">
                        {st.status === 'open'
                          ? `${day.exercises.length} ${day.exercises.length === 1 ? 'exercise' : 'exercises'} · not logged`
                          : st.status === 'done'
                            ? `Done · ${formatInt(toDisplay(st.volume, unit))} ${unit} lifted`
                            : `${st.done} of ${st.total} exercises logged`}
                      </span>
                    </span>
                    <Icon name={isOpen ? 'up' : 'down'} size={18} />
                  </button>
                </h2>
                {isOpen && (
                  <div className="day-fold-body" id={bodyId}>
                    <DayLog weekKey={weekKey} day={day} onSave={() => save(day.id)} />
                  </div>
                )}
              </section>
            );
          })}
        </div>
      )}

      {!isCurrent && (
        <button type="button" className="btn btn-quiet" onClick={() => navigate('/log', { replace: true })}>
          Back to this week
        </button>
      )}
    </>
  );
}
