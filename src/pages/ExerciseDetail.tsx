import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { BarChart, type Bar } from '../components/BarChart';
import { Icon } from '../components/Icon';
import { LineChart, type Point } from '../components/LineChart';
import { ConfirmSheet } from '../components/Sheet';
import { buildProgress, metric, recordsOf, trendOf, type WeekStat } from '../lib/analysis';
import { useCurrentWeek, useStore } from '../lib/store';
import { formatCompact, formatInt, formatWeight, toDisplay } from '../lib/units';
import { relativeWeek, weekIndex, weekKeyFromIndex, weekLongDate, weekNumber, weekRange, weekShortDate } from '../lib/weeks';
import { TrendBadge } from './Dashboard';

const RANGES = [
  { id: '8w', label: '8 weeks', weeks: 8 },
  { id: '6m', label: '6 months', weeks: 26 },
  { id: 'all', label: 'All', weeks: 104 },
] as const;
type RangeId = (typeof RANGES)[number]['id'];

export function ExerciseDetail() {
  const { key = '' } = useParams();
  const { state, dispatch } = useStore();
  const currentWeek = useCurrentWeek();
  const navigate = useNavigate();
  const unit = state.settings.unit;
  const [range, setRange] = useState<RangeId>('8w');
  const [confirmDelete, setConfirmDelete] = useState(false);

  const p = useMemo(() => buildProgress(state).find((x) => x.key === key), [state, key]);

  const back = (
    <Link viewTransition className="back" to="/">
      <Icon name="back" size={18} />
      Progress
    </Link>
  );

  if (!p || p.weeks.length === 0) {
    return (
      <>
        {back}
        <section className="empty">
          <h2>Nothing logged yet</h2>
          <p>This exercise has no logged sets.</p>
          <Link viewTransition className="btn btn-primary" to="/log">
            Log a workout
          </Link>
        </section>
      </>
    );
  }

  const current = weekIndex(currentWeek);
  const span = RANGES.find((r) => r.id === range)!.weeks;
  const from = range === 'all' ? Math.max(p.weeks[0].index, current - span + 1) : current - span + 1;
  const weeks = p.weeks.filter((w) => w.index >= from);
  const records = recordsOf(p);
  const trend = trendOf(p);
  const load = (kg: number) => `${formatWeight(kg, unit)} ${unit}`;
  const caption = (w: WeekStat) => `${relativeWeek(w.weekKey, currentWeek)} · ${weekRange(w.weekKey)}`;

  const points: Point[] = weeks.map((w) => ({
    x: w.index,
    caption: caption(w),
    value: p.bodyweight ? w.maxReps : Math.round(toDisplay(metric(p, w), unit) * 10) / 10,
  }));

  const byIndex = new Map(weeks.map((w) => [w.index, w]));
  const bars: Bar[] = [];
  if (weeks.length > 0) {
    for (let i = weeks[0].index; i <= Math.max(current, weeks[weeks.length - 1].index); i++) {
      const w = byIndex.get(i);
      const weekKey = weekKeyFromIndex(i);
      bars.push({
        tick: weekShortDate(weekKey),
        caption: `${relativeWeek(weekKey, currentWeek)} · ${weekRange(weekKey)}`,
        value: w ? (p.bodyweight ? w.totalReps : toDisplay(w.volume, unit)) : 0,
        soft: weekKey === currentWeek,
      });
    }
  }

  return (
    <>
      {back}
      <header className="page-head">
        <h1>{p.name}</h1>
        <p className="muted head-meta">
          <TrendBadge trend={trend} />
          {trend.dir === 'new'
            ? 'Log a second week to see a trend'
            : `over ${trend.span} ${trend.span === 1 ? 'week' : 'weeks'}`}
          {p.archived ? ' · not in your plan' : ''}
        </p>
      </header>

      <div className="segmented" role="group" aria-label="Time range">
        {RANGES.map((r) => (
          <button key={r.id} type="button" aria-pressed={range === r.id} onClick={() => setRange(r.id)}>
            {r.label}
          </button>
        ))}
      </div>

      {weeks.length === 0 ? (
        <section className="card">
          <p className="muted">No workouts logged in this period. Choose a longer range.</p>
        </section>
      ) : (
        <>
          <section className="card">
            <h2 className="card-title">{p.bodyweight ? 'Best set' : 'Estimated 1-rep max'}</h2>
            <p className="card-note">
              {p.bodyweight
                ? 'Most reps in a single set each week.'
                : 'Your best set each week, converted to a one-rep equivalent (Epley formula).'}
            </p>
            <LineChart
              points={points}
              format={(v) => (p.bodyweight ? `${v} reps` : `${v} ${unit}`)}
              formatTick={(v) => String(v)}
              xLabel={(x) => weekShortDate(weekKeyFromIndex(x))}
              valueLabel={p.bodyweight ? 'Reps' : `Est. 1RM (${unit})`}
              ariaLabel={`${p.bodyweight ? 'Best set' : 'Estimated one-rep max'} per week for ${p.name}`}
            />
          </section>

          <section className="card">
            <h2 className="card-title">{p.bodyweight ? 'Total reps per week' : 'Volume per week'}</h2>
            <p className="card-note">
              {p.bodyweight
                ? 'All reps over all sets.'
                : p.bodyLoad
                  ? 'Weight × reps over all sets, your body weight included.'
                  : 'Weight × reps over all sets.'}
            </p>
            <BarChart
              bars={bars}
              format={(v) => (p.bodyweight ? `${formatInt(v)} reps` : `${formatInt(v)} ${unit}`)}
              formatTick={formatCompact}
              valueLabel={p.bodyweight ? 'Reps' : `Volume (${unit})`}
              ariaLabel={`${p.bodyweight ? 'Total reps' : 'Volume'} per week for ${p.name}`}
            />
          </section>
        </>
      )}

      <section>
        <h2 className="section-title">Records</h2>
        <div className="tiles">
          {records.heaviest && (
            <div className="tile">
              <span className="tile-label">Heaviest set</span>
              <span className="tile-value">
                {formatWeight(records.heaviest.weight, unit)}
                <small> {unit} × {records.heaviest.reps}</small>
              </span>
              <span className="tile-sub">{weekLongDate(records.heaviest.weekKey)}</span>
            </div>
          )}
          {records.bestE1rm && (
            <div className="tile">
              <span className="tile-label">Best est. 1RM</span>
              <span className="tile-value">
                {formatWeight(records.bestE1rm.value, unit, 1)}
                <small> {unit}</small>
              </span>
              <span className="tile-sub">
                {load(records.bestE1rm.weight)} × {records.bestE1rm.reps}
              </span>
            </div>
          )}
          {records.mostReps && (
            <div className="tile">
              <span className="tile-label">Most reps in a set</span>
              <span className="tile-value">{records.mostReps.reps}</span>
              <span className="tile-sub">
                {p.bodyweight ? weekLongDate(records.mostReps.weekKey) : `at ${load(records.mostReps.weight)}`}
              </span>
            </div>
          )}
          {records.bestVolume && (
            <div className="tile">
              <span className="tile-label">Biggest week</span>
              <span className="tile-value">
                {formatCompact(toDisplay(records.bestVolume.volume, unit))}
                <small> {unit}</small>
              </span>
              <span className="tile-sub">{weekLongDate(records.bestVolume.weekKey)}</span>
            </div>
          )}
        </div>
      </section>

      {records.repsByWeight.length > 1 && (
        <section className="card">
          <h2 className="card-title">Best reps by weight</h2>
          <table className="table">
            <thead>
              <tr>
                <th scope="col">Weight</th>
                <th scope="col">Reps</th>
                <th scope="col">Week of</th>
              </tr>
            </thead>
            <tbody>
              {records.repsByWeight.map((r) => (
                <tr key={r.weight}>
                  <td>{load(r.weight)}</td>
                  <td>{r.reps}</td>
                  <td>{weekLongDate(r.weekKey)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}

      <section>
        <h2 className="section-title">History</h2>
        <ul className="history">
          {p.weeks
            .toReversed()
            .map((w) => (
              <li key={w.weekKey}>
                <span className="history-week">
                  Week {weekNumber(w.weekKey)}
                  <small>{weekLongDate(w.weekKey)}</small>
                </span>
                <span className="history-sets">
                  {w.sets
                    .map((s) => (s.weight > 0 ? `${formatWeight(s.weight, unit)}\u00a0×\u00a0${s.reps}` : `${s.reps}\u00a0reps`))
                    .join(' · ')}
                </span>
              </li>
            ))}
        </ul>
      </section>

      {p.archived && (
        <section className="card">
          <p className="muted">This exercise is not in your plan. Its history is kept until you delete it.</p>
          <button type="button" className="btn btn-danger-quiet" onClick={() => setConfirmDelete(true)}>
            <Icon name="trash" size={18} />
            Delete history
          </button>
        </section>
      )}

      {confirmDelete && (
        <ConfirmSheet
          title="Delete history?"
          message={`All logged sets for ${p.name} will be removed. This cannot be undone.`}
          confirmLabel="Delete history"
          onClose={() => setConfirmDelete(false)}
          onConfirm={() => {
            dispatch({ type: 'deleteHistory', exerciseIds: p.ids });
            navigate('/', { replace: true });
          }}
        />
      )}
    </>
  );
}
