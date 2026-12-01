import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { BarChart, type Bar } from '../components/BarChart';
import { Icon, type IconName } from '../components/Icon';
import { Sparkline } from '../components/Sparkline';
import {
  buildInsights,
  buildProgress,
  lastWorkout,
  metric,
  recordEvents,
  summarize,
  trendOf,
  workoutsInWeek,
  type ExerciseProgress,
  type InsightKind,
  type Trend,
} from '../lib/analysis';
import { bodyWeightChange, dateKeyOf, dayIndex, relativeDay } from '../lib/bodyweight';
import { useCurrentWeek, useStore } from '../lib/store';
import type { BodyWeightEntry, Unit } from '../lib/types';
import { formatCompact, formatInt, formatPct, formatSignedWeight, formatWeight, toDisplay } from '../lib/units';
import { relativeWeek, weekIndex, weekNumber, weekRange, weekShortDate } from '../lib/weeks';

const INSIGHT_ICON: Record<InsightKind, IconName> = {
  record: 'trophy',
  up: 'trendUp',
  down: 'trendDown',
  stall: 'pause',
  info: 'info',
};

const RECORD_WINDOW_WEEKS = 4;

export function TrendBadge({ trend }: { trend: Trend }) {
  if (trend.dir === 'new') return <span className="badge">New</span>;
  const icon: IconName = trend.dir === 'up' ? 'trendUp' : trend.dir === 'down' ? 'trendDown' : 'flat';
  const sign = trend.pct > 0 ? '+' : trend.pct < 0 ? '−' : '';
  const word = trend.dir === 'up' ? 'Up' : trend.dir === 'down' ? 'Down' : 'Steady';
  return (
    <span className={`badge badge-${trend.dir}`}>
      <Icon name={icon} size={14} />
      <span className="sr-only">{word} </span>
      {trend.dir === 'flat' ? 'Steady' : `${sign}${formatPct(trend.pct)}`}
    </span>
  );
}

function ExerciseCard({ p, unit }: { p: ExerciseProgress; unit: Unit }) {
  const last = p.weeks[p.weeks.length - 1];
  const trend = trendOf(p);
  const points = p.weeks.slice(-12).map((w) => ({ x: w.index, value: metric(p, w) }));
  return (
    <Link viewTransition className="row-card" to={`/exercise/${encodeURIComponent(p.key)}`}>
      <div className="row-main">
        <span className="row-title">{p.name}</span>
        <span className="row-sub">
          {p.bodyweight
            ? `Best set ${last.maxReps} reps`
            : `${formatWeight(last.bestSet.weight, unit)} ${unit} × ${last.bestSet.reps}`}
          {p.archived ? ' · not in plan' : ''}
        </span>
      </div>
      <Sparkline points={points} />
      <TrendBadge trend={trend} />
    </Link>
  );
}

const BODY_SPARK_ENTRIES = 12;

/** Latest body weight with its recent course, or an invitation to start logging it. */
function BodyWeightCard({ entries, unit }: { entries: BodyWeightEntry[]; unit: Unit }) {
  const latest = entries[entries.length - 1];
  if (!latest) {
    return (
      <section className="card">
        <h2 className="card-title">Body weight</h2>
        <p className="card-note">
          Follow your weight over time. Once it is logged, pull-ups, dips and other sets without a weight count towards
          your volume.
        </p>
        <Link viewTransition className="btn" to="/body">
          Log body weight
        </Link>
      </section>
    );
  }
  const change = bodyWeightChange(entries);
  const points = entries.slice(-BODY_SPARK_ENTRIES).map((e) => ({ x: dayIndex(e.date), value: e.kg }));
  return (
    <Link viewTransition className="row-card" to="/body">
      <div className="row-main">
        <span className="row-title">Body weight</span>
        <span className="row-sub">
          {formatWeight(latest.kg, unit, 1)} {unit} · {relativeDay(latest.date, dateKeyOf(new Date())).toLowerCase()}
        </span>
      </div>
      <Sparkline points={points} />
      {/* Neutral on purpose: whether up or down is good depends on the goal. */}
      {change && (
        <span className="badge">
          <span className="sr-only">Change </span>
          {formatSignedWeight(change.deltaKg, unit)} {unit}
        </span>
      )}
    </Link>
  );
}

export function Dashboard() {
  const { state } = useStore();
  const currentWeek = useCurrentWeek();
  const unit = state.settings.unit;

  const progress = useMemo(() => buildProgress(state), [state]);
  const summary = useMemo(() => summarize(state, currentWeek), [state, currentWeek]);
  const latest = useMemo(() => lastWorkout(state), [state]);
  const thisWeekDays = useMemo(() => workoutsInWeek(state, currentWeek), [state, currentWeek]);
  const insights = useMemo(
    () => buildInsights(progress, summary, (kg) => `${formatWeight(kg, unit)} ${unit}`),
    [progress, summary, unit],
  );
  const recentRecords = useMemo(() => {
    const from = weekIndex(currentWeek) - RECORD_WINDOW_WEEKS + 1;
    return recordEvents(progress).filter((e) => e.index >= from).length;
  }, [progress, currentWeek]);

  const withData = progress.filter((p) => p.weeks.length > 0);
  const hasPlan = state.plan.days.length > 0;
  const hasExercises = state.plan.days.some((d) => d.exercises.length > 0);

  const header = (
    <header className="page-head">
      <h1>Progress</h1>
      <p className="muted">
        Week {weekNumber(currentWeek)} · {weekRange(currentWeek)}
      </p>
    </header>
  );

  if (summary.totalSessions === 0) {
    return (
      <>
        {header}
        <section className="empty">
          <div className="empty-mark">
            <Icon name="dashboard" size={28} />
          </div>
          {!hasPlan || !hasExercises ? (
            <>
              <h2>Start with your plan</h2>
              <p>Set up your training days and the exercises you do. Your progress shows up here as soon as you log a workout.</p>
              <Link viewTransition className="btn btn-primary" to="/plan">
                {hasPlan ? 'Add exercises' : 'Create plan'}
              </Link>
            </>
          ) : (
            <>
              <h2>Log your first workout</h2>
              <p>Your plan is ready. Enter the weight and reps for each set, and this page turns them into charts and trends.</p>
              <Link viewTransition className="btn btn-primary" to="/log">
                Log a workout
              </Link>
            </>
          )}
        </section>
        <BodyWeightCard entries={state.bodyWeights} unit={unit} />
      </>
    );
  }

  const volumeText = (kg: number) => `${formatInt(toDisplay(kg, unit))} ${unit}`;
  const bars: Bar[] = summary.weeklyVolume.map((w) => ({
    tick: weekShortDate(w.weekKey),
    caption: `${relativeWeek(w.weekKey, currentWeek)} · ${weekRange(w.weekKey)}`,
    value: toDisplay(w.volume, unit),
    soft: w.weekKey === currentWeek,
  }));
  /** "+10% vs last time", with the direction in an icon too. */
  const changeLine = (pct: number | null, previous: { weekKey: string } | null) =>
    pct === null ? (
      <span className="tile-sub">{previous ? 'no volume to compare' : 'first time logged'}</span>
    ) : (
      <span className={`tile-sub ${pct > 1 ? 'is-up' : pct < -1 ? 'is-down' : ''}`}>
        <Icon name={pct > 1 ? 'trendUp' : pct < -1 ? 'trendDown' : 'flat'} size={14} />
        {pct > 0 ? '+' : pct < 0 ? '−' : ''}
        {formatPct(pct)} vs {previous ? relativeWeek(previous.weekKey, currentWeek).toLowerCase() : 'last time'}
      </span>
    );

  return (
    <>
      {header}

      <section className="tiles" aria-label="This week">
        <div className="tile tile-hero">
          <span className="tile-label">Days trained</span>
          <span className="tile-value">
            {summary.daysDone}
            <small> of {summary.daysPlanned}</small>
          </span>
          <span className="tile-sub">this week</span>
          {/* One block per planned day; the numbers above say the same in text. */}
          <div className="segments" aria-hidden="true">
            {Array.from({ length: summary.daysPlanned }, (_, i) => (
              <span key={i} className={`segment${i < summary.daysDone ? ' is-done' : ''}`} />
            ))}
          </div>
        </div>
        {latest && (
          <div className="tile">
            <span className="tile-label">Last workout</span>
            <span className="tile-value">
              {formatCompact(toDisplay(latest.volume, unit))}
              <small> {unit}</small>
            </span>
            <span className="tile-sub tile-day">
              {latest.dayName} · {relativeWeek(latest.weekKey, currentWeek).toLowerCase()}
            </span>
            {changeLine(latest.changePct, latest.previous)}
          </div>
        )}
        <div className="tile">
          <span className="tile-label">Streak</span>
          <span className="tile-value">
            {summary.streak}
            <small> {summary.streak === 1 ? 'week' : 'weeks'}</small>
          </span>
          <span className="tile-sub">in a row with a workout</span>
        </div>
        <div className="tile">
          <span className="tile-label">New records</span>
          <span className="tile-value">{recentRecords}</span>
          <span className="tile-sub">in the last {RECORD_WINDOW_WEEKS} weeks</span>
        </div>
      </section>

      {insights.length > 0 && (
        <section className="card">
          <h2 className="card-title">What stands out</h2>
          <ul className="insights">
            {insights.map((insight, i) => {
              const body = (
                <>
                  <span className={`insight-icon is-${insight.kind}`}>
                    <Icon name={INSIGHT_ICON[insight.kind]} size={16} />
                  </span>
                  <span>{insight.text}</span>
                </>
              );
              return (
                <li key={i}>
                  {insight.exerciseKey ? (
                    <Link viewTransition className="insight" to={`/exercise/${encodeURIComponent(insight.exerciseKey)}`}>
                      {body}
                    </Link>
                  ) : (
                    <div className="insight">{body}</div>
                  )}
                </li>
              );
            })}
          </ul>
        </section>
      )}

      <section className="card">
        <h2 className="card-title">Weekly volume</h2>
        <p className="card-note">
          Weight × reps over all sets, last 12 weeks.
          {state.bodyWeights.length > 0 ? ' Sets without a weight count your body weight.' : ''} The lighter bar is this
          week, still in progress.
        </p>
        <BarChart
          bars={bars}
          format={(v) => `${formatInt(v)} ${unit}`}
          formatTick={formatCompact}
          valueLabel={`Volume (${unit})`}
          ariaLabel={`Weekly volume for the last 12 weeks. This week ${volumeText(summary.volumeThisWeek)}`}
        />
        <h3 className="day-volume-title">This week by day</h3>
        {thisWeekDays.length === 0 ? (
          <p className="card-note">No workout logged this week yet.</p>
        ) : (
          <ul className="day-volume">
            {thisWeekDays.map((d) => (
              <li key={d.dayId}>
                <span className="day-volume-name">{d.dayName}</span>
                <span className="day-volume-value">{volumeText(d.volume)}</span>
                {d.changePct === null ? (
                  <span className="day-volume-change">{d.previous ? '–' : 'first time'}</span>
                ) : (
                  <span
                    className={`day-volume-change ${d.changePct > 1 ? 'is-up' : d.changePct < -1 ? 'is-down' : ''}`}
                    title={`Compared with ${d.dayName} ${relativeWeek(d.previous!.weekKey, currentWeek).toLowerCase()}`}
                  >
                    <Icon name={d.changePct > 1 ? 'trendUp' : d.changePct < -1 ? 'trendDown' : 'flat'} size={14} />
                    <span className="sr-only">{d.changePct > 1 ? 'up' : d.changePct < -1 ? 'down' : 'about the same'} </span>
                    {d.changePct > 0 ? '+' : d.changePct < 0 ? '−' : ''}
                    {formatPct(d.changePct)}
                  </span>
                )}
              </li>
            ))}
          </ul>
        )}
        {thisWeekDays.length > 0 && (
          <p className="card-note">Change against the same day the last time it was trained.</p>
        )}
      </section>

      <BodyWeightCard entries={state.bodyWeights} unit={unit} />

      <section>
        <h2 className="section-title">Exercises</h2>
        <p className="section-note">
          Trend compares your latest best set with about four weeks earlier. Tap an exercise for the full history.
        </p>
        <div className="row-list">
          {withData.map((p) => (
            <ExerciseCard key={p.key} p={p} unit={unit} />
          ))}
        </div>
      </section>
    </>
  );
}
