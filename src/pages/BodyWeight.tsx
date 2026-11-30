import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Icon } from '../components/Icon';
import { LineChart, type Point } from '../components/LineChart';
import { NumberField } from '../components/NumberField';
import { ConfirmSheet } from '../components/Sheet';
import {
  bodyWeightChange,
  dateKeyFromIndex,
  dateKeyOf,
  dayIndex,
  isDateKey,
  longDay,
  relativeDay,
  shortDay,
} from '../lib/bodyweight';
import { useStore } from '../lib/store';
import type { BodyWeightEntry, Unit } from '../lib/types';
import { formatSignedWeight, formatWeight, fromDisplay, toDisplay } from '../lib/units';

const RANGES = [
  { id: '8w', label: '8 weeks', days: 56 },
  { id: '6m', label: '6 months', days: 182 },
  { id: 'all', label: 'All', days: Infinity },
] as const;
type RangeId = (typeof RANGES)[number]['id'];

const HISTORY_PREVIEW = 10;
/** Anything outside this is a typing mistake. */
const MIN_KG = 20;
const MAX_KG = 400;

const round1 = (n: number) => Math.round(n * 10) / 10;
const shown = (kg: number, unit: Unit) => `${formatWeight(kg, unit, 1)} ${unit}`;

/** Today's date, refreshed when the app comes back to the foreground. */
function useToday(): string {
  const [today, setToday] = useState(() => dateKeyOf(new Date()));
  useEffect(() => {
    const refresh = () => setToday(dateKeyOf(new Date()));
    document.addEventListener('visibilitychange', refresh);
    return () => document.removeEventListener('visibilitychange', refresh);
  }, []);
  return today;
}

export function BodyWeightPage() {
  const { state, dispatch } = useStore();
  const unit = state.settings.unit;
  const entries = state.bodyWeights;
  const today = useToday();
  const stored = (date: string) => {
    const entry = entries.find((e) => e.date === date);
    return entry ? round1(toDisplay(entry.kg, unit)) : null;
  };

  const [date, setDate] = useState(today);
  const [weight, setWeight] = useState<number | null>(() => stored(today));
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const [range, setRange] = useState<RangeId>('8w');
  const [showAll, setShowAll] = useState(false);
  const [pendingDelete, setPendingDelete] = useState<BodyWeightEntry | null>(null);

  const save = (e: FormEvent) => {
    e.preventDefault();
    const kg = weight === null ? 0 : fromDisplay(weight, unit);
    if (!isDateKey(date) || date > today) {
      setMessage({ ok: false, text: 'Choose a date that is not in the future.' });
      return;
    }
    if (kg < MIN_KG || kg > MAX_KG) {
      setMessage({
        ok: false,
        text: `Enter a weight between ${formatWeight(MIN_KG, unit, 0)} and ${formatWeight(MAX_KG, unit, 0)} ${unit}.`,
      });
      return;
    }
    dispatch({ type: 'setBodyWeight', date, kg });
    setMessage({ ok: true, text: `Saved ${shown(kg, unit)} for ${relativeDay(date, today).toLowerCase()}.` });
  };

  const latest = entries[entries.length - 1];
  const change = bodyWeightChange(entries);
  const span = RANGES.find((r) => r.id === range)!.days;
  const from = dayIndex(today) - span + 1;
  const points: Point[] = entries
    .filter((e) => dayIndex(e.date) >= from)
    .map((e) => ({ x: dayIndex(e.date), caption: longDay(e.date), value: round1(toDisplay(e.kg, unit)) }));
  const newestFirst = entries.toReversed();
  const listed = showAll ? newestFirst : newestFirst.slice(0, HISTORY_PREVIEW);

  return (
    <>
      <Link viewTransition className="back" to="/">
        <Icon name="back" size={18} />
        Progress
      </Link>
      <header className="page-head">
        <h1>Body weight</h1>
        <p className="muted">
          Sets logged without a weight count your body weight × reps, so pull-ups and dips show up in your volume.
        </p>
      </header>

      <section className="card">
        <h2 className="card-title">Log your weight</h2>
        <form className="form" onSubmit={save} noValidate>
          <div className="field-pair">
            <label className="field">
              <span>Weight ({unit})</span>
              <NumberField
                decimal
                label={`Weight (${unit})`}
                value={weight}
                placeholder={latest ? formatWeight(latest.kg, unit, 1) : '0'}
                onChange={(v) => {
                  setWeight(v);
                  setMessage(null);
                }}
              />
            </label>
            <label className="field">
              <span>Date</span>
              <input
                type="date"
                name="date"
                value={date}
                max={today}
                required
                onChange={(e) => {
                  setDate(e.target.value);
                  setWeight(stored(e.target.value));
                  setMessage(null);
                }}
              />
            </label>
          </div>
          <button type="submit" className="btn btn-primary">
            {stored(date) === null ? 'Save' : 'Update'}
          </button>
        </form>
        {message && (
          <p className={`notice ${message.ok ? 'is-ok' : 'is-error'}`} role={message.ok ? 'status' : 'alert'}>
            <Icon name={message.ok ? 'check' : 'info'} size={16} />
            {message.text}
          </p>
        )}
      </section>

      {latest && (
        <>
          <section className="tiles" aria-label="Summary">
            <div className="tile">
              <span className="tile-label">Latest</span>
              <span className="tile-value">
                {formatWeight(latest.kg, unit, 1)}
                <small> {unit}</small>
              </span>
              <span className="tile-sub">{relativeDay(latest.date, today)}</span>
            </div>
            <div className="tile">
              <span className="tile-label">Change</span>
              <span className="tile-value">
                {change ? formatSignedWeight(change.deltaKg, unit) : '–'}
                {change && <small> {unit}</small>}
              </span>
              <span className="tile-sub">{change ? `since ${longDay(change.base.date)}` : 'Needs a second entry'}</span>
            </div>
          </section>

          <div className="segmented" role="group" aria-label="Time range">
            {RANGES.map((r) => (
              <button key={r.id} type="button" aria-pressed={range === r.id} onClick={() => setRange(r.id)}>
                {r.label}
              </button>
            ))}
          </div>

          <section className="card">
            <h2 className="card-title">Trend</h2>
            {points.length === 0 ? (
              <p className="card-note">No entries in this period. Choose a longer range.</p>
            ) : (
              <LineChart
                points={points}
                format={(v) => `${v} ${unit}`}
                formatTick={(v) => String(v)}
                xLabel={(x) => shortDay(dateKeyFromIndex(x))}
                valueLabel={`Weight (${unit})`}
                xHeading="Date"
                ariaLabel="Body weight over time"
              />
            )}
          </section>

          <section>
            <h2 className="section-title">Entries</h2>
            <ul className="history body-history">
              {listed.map((entry) => (
                <li key={entry.date}>
                  <span className="history-week">{relativeDay(entry.date, today)}</span>
                  <span className="history-sets">{shown(entry.kg, unit)}</span>
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label={`Delete the entry of ${longDay(entry.date)}`}
                    onClick={() => setPendingDelete(entry)}
                  >
                    <Icon name="trash" size={18} />
                  </button>
                </li>
              ))}
            </ul>
            {newestFirst.length > HISTORY_PREVIEW && !showAll && (
              <button type="button" className="btn btn-quiet" onClick={() => setShowAll(true)}>
                Show all {newestFirst.length} entries
              </button>
            )}
          </section>
        </>
      )}

      {pendingDelete && (
        <ConfirmSheet
          title="Delete this entry?"
          message={`${shown(pendingDelete.kg, unit)} on ${longDay(pendingDelete.date)} will be removed.`}
          confirmLabel="Delete entry"
          onClose={() => setPendingDelete(null)}
          onConfirm={() => {
            dispatch({ type: 'deleteBodyWeight', date: pendingDelete.date });
            if (pendingDelete.date === date) setWeight(null);
            setPendingDelete(null);
            setMessage(null);
          }}
        />
      )}
    </>
  );
}
