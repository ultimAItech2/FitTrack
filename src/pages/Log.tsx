import { Link, Navigate, useNavigate, useParams } from 'react-router-dom';
import { Icon } from '../components/Icon';
import { dayStatus } from '../lib/analysis';
import { useCurrentWeek, useStore } from '../lib/store';
import { formatInt, toDisplay } from '../lib/units';
import { addWeeks, isWeekKey, relativeWeek, weekIndex, weekNumber, weekRange } from '../lib/weeks';

export function Log() {
  const params = useParams();
  const { state } = useStore();
  const currentWeek = useCurrentWeek();
  const navigate = useNavigate();
  const unit = state.settings.unit;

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
        <p className="muted">Enter weight and reps for each set. Everything is saved as you type.</p>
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
        <div className="row-list">
          {days.map((day, i) => {
            const st = dayStatus(state, weekKey, day);
            const empty = day.exercises.length === 0;
            return (
              <Link viewTransition
                key={day.id}
                className={`row-card day-row${empty ? ' is-disabled' : ''}`}
                to={empty ? '/plan' : `/log/${weekKey}/${day.id}`}
              >
                <span className={`status status-${st.status}`} aria-hidden="true">
                  {st.status === 'done' ? <Icon name="check" size={18} /> : i + 1}
                </span>
                <div className="row-main">
                  <span className="row-title">{day.name}</span>
                  <span className="row-sub">
                    {empty
                      ? 'No exercises yet. Tap to add some.'
                      : st.status === 'open'
                        ? `${day.exercises.length} ${day.exercises.length === 1 ? 'exercise' : 'exercises'} · not logged`
                        : st.status === 'done'
                          ? `Done · ${formatInt(toDisplay(st.volume, unit))} ${unit} lifted`
                          : `${st.done} of ${st.total} exercises logged`}
                  </span>
                </div>
                <Icon name="forward" size={18} />
              </Link>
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
