import { useMemo } from 'react';
import { Link, Navigate, useParams } from 'react-router-dom';
import { Icon } from '../components/Icon';
import { NumberField } from '../components/NumberField';
import { completeSets, e1rm, lastPerformance, type CompleteSet, type LastPerformance } from '../lib/analysis';
import { useCurrentWeek, useStore } from '../lib/store';
import { sessionKey, type Exercise, type SetEntry, type Unit } from '../lib/types';
import { formatWeight, fromDisplay, toDisplay } from '../lib/units';
import { isWeekKey, relativeWeek, weekNumber, weekRange } from '../lib/weeks';

const MAX_SETS = 12;
const blank = (): SetEntry => ({ weight: null, reps: null });
const round2 = (n: number) => Math.round(n * 100) / 100;

function setText(s: CompleteSet, unit: Unit): string {
  return s.weight > 0 ? `${formatWeight(s.weight, unit)}\u00a0×\u00a0${s.reps}` : `${s.reps}\u00a0reps`;
}

/** Best set of a session as one comparable number: estimated max, or reps when unweighted. */
function best(sets: CompleteSet[]): number {
  const weighted = sets.some((s) => s.weight > 0);
  return Math.max(...sets.map((s) => (weighted ? e1rm(s.weight, s.reps) : s.reps)));
}

interface CardProps {
  exercise: Exercise;
  stored: SetEntry[] | undefined;
  previous: LastPerformance | null;
  previousLabel: string;
  unit: Unit;
  onChange: (sets: SetEntry[]) => void;
}

function ExerciseLog({ exercise, stored, previous, previousLabel, unit, onChange }: CardProps) {
  const rows = stored ?? Array.from({ length: exercise.targetSets }, blank);
  const done = completeSets(rows);
  const prev = previous?.sets ?? [];
  const hint = (i: number) => prev[Math.min(i, prev.length - 1)];

  const update = (i: number, patch: Partial<SetEntry>) =>
    onChange(rows.map((row, index) => (index === i ? { ...row, ...patch } : row)));

  const fillFromPrevious = () => {
    const count = Math.max(rows.length, prev.length);
    onChange(
      Array.from({ length: count }, (_, i) => {
        const row = rows[i] ?? blank();
        if (row.weight != null || row.reps != null || !prev[i]) return row;
        return { weight: prev[i].weight > 0 ? prev[i].weight : null, reps: prev[i].reps };
      }),
    );
  };

  const hasEmptyRow = rows.some((r) => r.weight == null && r.reps == null);
  let verdict: { cls: string; text: string } | null = null;
  if (done.length > 0 && prev.length > 0) {
    const now = best(done);
    const before = best(prev);
    verdict =
      now > before * 1.001
        ? { cls: 'is-up', text: 'Beat last time' }
        : now < before * 0.999
          ? { cls: 'is-down', text: 'Below last time' }
          : { cls: '', text: 'Same as last time' };
  }

  return (
    <section className="card log-card">
      <div className="log-head">
        <h2 className="card-title">{exercise.name}</h2>
        <span className="muted">
          {exercise.targetReps ? `${exercise.targetSets} × ${exercise.targetReps}` : `${exercise.targetSets} ${exercise.targetSets === 1 ? 'set' : 'sets'}`}
        </span>
      </div>
      {exercise.note && <p className="card-note">{exercise.note}</p>}

      {previous ? (
        <div className="last">
          <p>
            <span className="muted">{previousLabel}:</span> {prev.map((s) => setText(s, unit)).join(' · ')}
          </p>
          {hasEmptyRow && (
            <button type="button" className="chip-btn" onClick={fillFromPrevious}>
              Use these
            </button>
          )}
        </div>
      ) : (
        <p className="last muted">First time logging this exercise.</p>
      )}

      <div className="sets" role="group" aria-label={`Sets for ${exercise.name}`}>
        <div className="set-row set-head" aria-hidden="true">
          <span>#</span>
          <span>Weight ({unit})</span>
          <span>Reps</span>
          <span />
        </div>
        {rows.map((row, i) => {
          const h = hint(i);
          const complete = row.reps != null && row.reps > 0;
          return (
            <div className={`set-row${complete ? ' is-complete' : ''}`} key={i}>
              <span className="set-index">{complete ? <Icon name="check" size={16} /> : i + 1}</span>
              <NumberField
                decimal
                label={`Set ${i + 1} weight in ${unit}`}
                value={row.weight == null ? null : round2(toDisplay(row.weight, unit))}
                placeholder={h ? (h.weight > 0 ? formatWeight(h.weight, unit) : '–') : '0'}
                onChange={(v) => update(i, { weight: v == null ? null : fromDisplay(v, unit) })}
              />
              <NumberField
                label={`Set ${i + 1} reps`}
                value={row.reps}
                placeholder={h ? String(h.reps) : '0'}
                onChange={(v) => update(i, { reps: v })}
              />
              <button
                type="button"
                className="icon-btn"
                aria-label={`Remove set ${i + 1}`}
                disabled={rows.length <= 1}
                onClick={() => onChange(rows.filter((_, index) => index !== i))}
              >
                <Icon name="close" size={18} />
              </button>
            </div>
          );
        })}
      </div>

      <div className="log-foot">
        <button
          type="button"
          className="chip-btn"
          disabled={rows.length >= MAX_SETS}
          onClick={() => onChange([...rows, { weight: rows[rows.length - 1]?.weight ?? null, reps: null }])}
        >
          <Icon name="plus" size={16} />
          Add set
        </button>
        {verdict && (
          <span className={`verdict ${verdict.cls}`}>
            {verdict.cls && <Icon name={verdict.cls === 'is-up' ? 'trendUp' : 'trendDown'} size={14} />}
            {verdict.text}
          </span>
        )}
      </div>
    </section>
  );
}

export function LogDay() {
  const { weekKey = '', dayId = '' } = useParams();
  const { state, dispatch } = useStore();
  const currentWeek = useCurrentWeek();
  const unit = state.settings.unit;
  const day = state.plan.days.find((d) => d.id === dayId);
  const validWeek = isWeekKey(weekKey);

  const previous = useMemo(() => {
    const map = new Map<string, LastPerformance | null>();
    if (day && validWeek) for (const e of day.exercises) map.set(e.id, lastPerformance(state, e.id, weekKey));
    return map;
    // Earlier weeks do not change while this week is being edited.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [day, validWeek, weekKey]);

  if (!day || !validWeek) return <Navigate to="/log" replace />;

  const session = state.sessions[sessionKey(weekKey, day.id)];
  const backTo = weekKey === currentWeek ? '/log' : `/log/${weekKey}`;
  const loggedCount = day.exercises.filter((e) => completeSets(session?.entries[e.id]).length > 0).length;

  return (
    <>
      <Link viewTransition className="back" to={backTo}>
        <Icon name="back" size={18} />
        {relativeWeek(weekKey, currentWeek)}
      </Link>
      <header className="page-head">
        <h1>{day.name}</h1>
        <p className="muted">
          Week {weekNumber(weekKey)} · {weekRange(weekKey)} · {loggedCount} of {day.exercises.length} logged
        </p>
      </header>

      {day.exercises.map((exercise) => {
        const prev = previous.get(exercise.id) ?? null;
        return (
          <ExerciseLog
            key={exercise.id}
            exercise={exercise}
            stored={session?.entries[exercise.id]}
            previous={prev}
            previousLabel={prev ? relativeWeek(prev.weekKey, weekKey).replace('This week', 'Earlier') : ''}
            unit={unit}
            onChange={(sets) =>
              dispatch({
                type: 'setSets',
                weekKey,
                dayId: day.id,
                exerciseId: exercise.id,
                sets,
                at: new Date().toISOString(),
              })
            }
          />
        );
      })}

      <p className="muted saved-note">Leave the weight empty for bodyweight exercises. Saved automatically.</p>
      <Link viewTransition className="btn btn-primary" to={backTo}>
        Done
      </Link>
    </>
  );
}
