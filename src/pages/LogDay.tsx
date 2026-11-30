import { useMemo, useState, type FormEvent } from 'react';
import { Link, Navigate, useParams } from 'react-router-dom';
import { Icon } from '../components/Icon';
import { NumberField } from '../components/NumberField';
import { SetsStepper } from '../components/SetsStepper';
import { ConfirmSheet, Sheet, useSheetDismiss } from '../components/Sheet';
import {
  completeSets,
  dayStatus,
  e1rm,
  exerciseTemplates,
  lastPerformance,
  nameKey,
  sessionSlots,
  type CompleteSet,
  type LastPerformance,
  type Slot,
  type Template,
} from '../lib/analysis';
import { newId } from '../lib/ids';
import { restFor, useRestTimer } from '../lib/rest';
import { useCurrentWeek, useStore } from '../lib/store';
import { nextStep } from '../lib/suggest';
import {
  MAX_EXTRAS,
  MAX_SETS,
  sessionKey,
  type Exercise,
  type SessionExercise,
  type SetEntry,
  type Unit,
} from '../lib/types';
import { formatWeight, fromDisplay, toDisplay } from '../lib/units';
import { isWeekKey, relativeWeek, weekNumber, weekRange } from '../lib/weeks';

const DEFAULT_SETS = 3;
const MAX_SUGGESTIONS = 6;
const blank = (): SetEntry => ({ weight: null, reps: null });
const isBlank = (row: SetEntry) => row.weight == null && row.reps == null;
const round2 = (n: number) => Math.round(n * 100) / 100;

function setText(s: CompleteSet, unit: Unit): string {
  return s.weight > 0 ? `${formatWeight(s.weight, unit)} × ${s.reps}` : `${s.reps} reps`;
}

/** Best set of a session as one comparable number: estimated max, or reps when unweighted. */
function best(sets: CompleteSet[]): number {
  const weighted = sets.some((s) => s.weight > 0);
  return Math.max(...sets.map((s) => (weighted ? e1rm(s.weight, s.reps) : s.reps)));
}

interface CardProps {
  slot: Slot;
  stored: SetEntry[] | undefined;
  previous: LastPerformance | null;
  previousLabel: string;
  unit: Unit;
  onChange: (sets: SetEntry[]) => void;
  /** A set just got its reps: the moment a rest starts. */
  onSetDone: () => void;
  onSwap: () => void;
  onRemove: () => void;
}

function ExerciseLog({ slot, stored, previous, previousLabel, unit, onChange, onSetDone, onSwap, onRemove }: CardProps) {
  const { exercise } = slot;
  const rows = stored ?? Array.from({ length: exercise.targetSets }, blank);
  const done = completeSets(rows);
  const prev = previous?.sets ?? [];
  const hint = (i: number) => prev[Math.min(i, prev.length - 1)];
  const step = nextStep(exercise, prev, unit);
  // On a body weight exercise the field holds what is added on top of the body.
  const weightWord = exercise.bodyweight ? 'Extra' : 'Weight';

  const update = (i: number, patch: Partial<SetEntry>) => {
    const had = (rows[i].reps ?? 0) > 0;
    onChange(rows.map((row, index) => (index === i ? { ...row, ...patch } : row)));
    if (!had && (patch.reps ?? 0) > 0) onSetDone();
  };

  const fillFromPrevious = () => {
    const count = Math.max(rows.length, prev.length);
    onChange(
      Array.from({ length: count }, (_, i) => {
        const row = rows[i] ?? blank();
        if (!isBlank(row) || !prev[i]) return row;
        return { weight: prev[i].weight > 0 ? prev[i].weight : null, reps: prev[i].reps };
      }),
    );
  };

  /** Puts the suggested weight into every row that is still empty; the reps stay open. */
  const fillWeight = (kg: number) => onChange(rows.map((row) => (isBlank(row) ? { ...row, weight: kg } : row)));

  const hasEmptyRow = rows.some(isBlank);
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
      {slot.extra && (
        <p className="card-note">
          {slot.replaces ? `Instead of ${slot.replaces.name}, this workout only.` : 'Added for this workout only.'}
        </p>
      )}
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

      {step && (
        <div className={`next-step${step.kind === 'raise' ? ' is-raise' : ''}`}>
          <Icon name={step.kind === 'raise' ? 'plus' : 'flat'} size={16} />
          <p>
            <span className="sr-only">Suggestion: </span>
            {step.text}
          </p>
          {step.weight !== undefined && hasEmptyRow && (
            <button type="button" className="chip-btn" onClick={() => fillWeight(step.weight!)}>
              Use {formatWeight(step.weight, unit)}&nbsp;{unit}
            </button>
          )}
        </div>
      )}

      <div className="sets" role="group" aria-label={`Sets for ${exercise.name}`}>
        <div className="set-row set-head" aria-hidden="true">
          <span>#</span>
          <span>
            {weightWord} ({unit})
          </span>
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
                label={`Set ${i + 1} ${weightWord.toLowerCase()} in ${unit}`}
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
        <div className="log-actions">
          <button
            type="button"
            className="chip-btn"
            disabled={rows.length >= MAX_SETS}
            onClick={() => onChange([...rows, { weight: rows[rows.length - 1]?.weight ?? null, reps: null }])}
          >
            <Icon name="plus" size={16} />
            Add set
          </button>
          {slot.extra ? (
            <button type="button" className="chip-btn chip-quiet" onClick={onRemove}>
              {slot.replaces ? 'Undo swap' : 'Remove'}
            </button>
          ) : (
            // Once sets are logged the exercise stays; nothing that was entered is ever hidden.
            stored === undefined && (
              <button type="button" className="chip-btn chip-quiet" onClick={onSwap} aria-label={`Swap ${exercise.name} for another exercise`}>
                <Icon name="swap" size={16} />
                Swap
              </button>
            )
          )}
        </div>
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

interface PickProps {
  /** The planned exercise to stand in for, or null when adding one on top. */
  planned: Exercise | null;
  templates: Template[];
  /** Names already part of this workout. */
  taken: Set<string>;
  onPick: (exercise: SessionExercise) => void;
}

function PickForm({ planned, templates, taken, onPick }: PickProps) {
  const dismiss = useSheetDismiss();
  const [name, setName] = useState('');
  const [sets, setSets] = useState(planned?.targetSets ?? DEFAULT_SETS);
  const [reps, setReps] = useState(planned?.targetReps ?? '');
  const [error, setError] = useState('');

  const key = nameKey(name);
  const matches = templates
    .filter((t) => {
      const k = nameKey(t.name);
      return k !== key && k.includes(key) && !taken.has(k);
    })
    .slice(0, MAX_SUGGESTIONS);

  const choose = (t: Template) => {
    setName(t.name);
    setError('');
    if (t.targetSets !== undefined) setSets(t.targetSets);
    if (t.targetReps !== undefined) setReps(t.targetReps);
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const trimmed = name.trim();
    if (!trimmed) return;
    if (taken.has(key)) {
      setError(`${trimmed} is already part of this workout.`);
      return;
    }
    // A known name brings its rest time and body weight setting along.
    const known = templates.find((t) => nameKey(t.name) === key);
    const rest = known ? known.restSeconds : planned?.restSeconds;
    const exercise: SessionExercise = {
      id: newId(),
      name: known?.name ?? trimmed,
      targetSets: sets,
      targetReps: reps.trim(),
      note: '',
    };
    if (rest !== undefined) exercise.restSeconds = rest;
    if (known?.bodyweight) exercise.bodyweight = true;
    if (planned) exercise.replaces = planned.id;
    onPick(exercise);
    dismiss();
  };

  return (
    <form className="form" onSubmit={submit}>
      <p className="sheet-text">
        {planned ? 'Log something else in its place.' : 'Log something that is not in your plan.'} It counts for this
        workout only; your plan stays as it is.
      </p>
      <label className="field">
        <span>Name</span>
        <input
          type="text"
          name="exercise"
          value={name}
          onChange={(e) => {
            setName(e.target.value);
            setError('');
          }}
          placeholder="e.g. Dumbbell press"
          maxLength={60}
          autoFocus
          autoComplete="off"
          autoCapitalize="sentences"
          enterKeyHint="done"
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? 'pick-error' : undefined}
          required
        />
      </label>
      {error && (
        <p className="notice is-error" id="pick-error" role="alert">
          <Icon name="info" size={16} />
          {error}
        </p>
      )}
      {matches.length > 0 && (
        <div className="suggest" role="group" aria-label="Exercises you have used before">
          {matches.map((t) => (
            <button type="button" className="chip-btn" key={t.name} onClick={() => choose(t)}>
              {t.name}
            </button>
          ))}
        </div>
      )}
      <div className="field-row">
        <SetsStepper value={sets} onChange={setSets} />
        <label className="field">
          <span>Target reps (optional)</span>
          <input
            type="text"
            name="reps"
            inputMode="text"
            value={reps}
            onChange={(e) => setReps(e.target.value)}
            placeholder="e.g. 8–12"
            maxLength={12}
            autoComplete="off"
          />
        </label>
      </div>
      <div className="sheet-actions">
        <button type="submit" className="btn btn-primary" disabled={!name.trim()}>
          {planned ? 'Swap' : 'Add exercise'}
        </button>
      </div>
    </form>
  );
}

type Dialog =
  | { kind: 'add' }
  | { kind: 'swap'; planned: Exercise }
  | { kind: 'remove'; slot: Slot; sets: number };

export function LogDay() {
  const { weekKey = '', dayId = '' } = useParams();
  const { state, dispatch } = useStore();
  const currentWeek = useCurrentWeek();
  const restTimer = useRestTimer();
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const unit = state.settings.unit;
  const day = state.plan.days.find((d) => d.id === dayId);
  const validWeek = isWeekKey(weekKey);
  const session = day ? state.sessions[sessionKey(weekKey, day.id)] : undefined;
  const extras = session?.extras;

  const slots = useMemo(() => (day ? sessionSlots(day, session) : []), [day, session]);

  const previous = useMemo(() => {
    const map = new Map<string, LastPerformance | null>();
    if (validWeek) for (const slot of slots) map.set(slot.exercise.id, lastPerformance(state, slot.exercise.id, weekKey));
    return map;
    // Earlier weeks do not change while this week is being edited, so this only
    // has to follow the list of exercises.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [day, validWeek, weekKey, extras]);

  const templates = useMemo(() => exerciseTemplates(state), [state]);

  if (!day || !validWeek) return <Navigate to="/log" replace />;

  const at = () => new Date().toISOString();
  const backTo = weekKey === currentWeek ? '/log' : `/log/${weekKey}`;
  const status = dayStatus(state, weekKey, day);
  const taken = new Set(slots.map((slot) => nameKey(slot.exercise.name)));
  const close = () => setDialog(null);
  const remove = (slot: Slot) => dispatch({ type: 'removeExtra', weekKey, dayId: day.id, exerciseId: slot.exercise.id, at: at() });

  return (
    <>
      <Link viewTransition className="back" to={backTo}>
        <Icon name="back" size={18} />
        {relativeWeek(weekKey, currentWeek)}
      </Link>
      <header className="page-head">
        <h1>{day.name}</h1>
        <p className="muted">
          Week {weekNumber(weekKey)} · {weekRange(weekKey)} · {status.done} of {status.total} logged
        </p>
      </header>

      {slots.map((slot) => {
        const { exercise } = slot;
        const prev = previous.get(exercise.id) ?? null;
        const stored = session?.entries[exercise.id];
        return (
          <ExerciseLog
            key={exercise.id}
            slot={slot}
            stored={stored}
            previous={prev}
            previousLabel={prev ? relativeWeek(prev.weekKey, weekKey).replace('This week', 'Earlier') : ''}
            unit={unit}
            onChange={(sets) => dispatch({ type: 'setSets', weekKey, dayId: day.id, exerciseId: exercise.id, sets, at: at() })}
            onSetDone={() => {
              // Filling in an earlier week is bookkeeping, not training.
              if (weekKey === currentWeek) restTimer.start(restFor(exercise, state.settings.restSeconds), exercise.name);
            }}
            onSwap={() => setDialog({ kind: 'swap', planned: exercise })}
            onRemove={() => {
              const sets = completeSets(stored).length;
              if (sets > 0) setDialog({ kind: 'remove', slot, sets });
              else remove(slot);
            }}
          />
        );
      })}

      <button
        type="button"
        className="btn"
        onClick={() => setDialog({ kind: 'add' })}
        disabled={(extras?.length ?? 0) >= MAX_EXTRAS}
      >
        <Icon name="plus" size={18} />
        Add exercise to this workout
      </button>

      <p className="muted saved-note">Leave the weight empty for bodyweight exercises. Saved automatically.</p>
      <Link viewTransition className="btn btn-primary" to={backTo}>
        Done
      </Link>

      {(dialog?.kind === 'add' || dialog?.kind === 'swap') && (
        <Sheet title={dialog.kind === 'swap' ? `Swap ${dialog.planned.name}` : 'Add exercise'} onClose={close}>
          <PickForm
            planned={dialog.kind === 'swap' ? dialog.planned : null}
            templates={templates}
            taken={taken}
            onPick={(exercise) => dispatch({ type: 'addExtra', weekKey, dayId: day.id, exercise, at: at() })}
          />
        </Sheet>
      )}

      {dialog?.kind === 'remove' && (
        <ConfirmSheet
          title={`Remove ${dialog.slot.exercise.name}?`}
          message={`Its ${dialog.sets} logged ${dialog.sets === 1 ? 'set' : 'sets'} from this workout will be deleted.${
            dialog.slot.replaces ? ` ${dialog.slot.replaces.name} comes back in its place.` : ''
          }`}
          confirmLabel={dialog.slot.replaces ? 'Undo swap' : 'Remove exercise'}
          onClose={close}
          onConfirm={() => {
            remove(dialog.slot);
            close();
          }}
        />
      )}
    </>
  );
}
