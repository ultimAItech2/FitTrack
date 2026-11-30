// Body weight entries belong to a calendar day ("2026-11-30"), not to an
// instant. As in weeks.ts, all arithmetic runs on UTC dates built from local
// calendar days, so time zones and daylight saving cannot move an entry.
import type { BodyWeightEntry } from './types';
import { weekKeyOf, weekStart } from './weeks';

const DAY = 86_400_000;

const pad = (n: number) => String(n).padStart(2, '0');

function parts(key: string): [number, number, number] {
  return [Number(key.slice(0, 4)), Number(key.slice(5, 7)), Number(key.slice(8, 10))];
}

export function dateKeyOf(local: Date): string {
  return `${local.getFullYear()}-${pad(local.getMonth() + 1)}-${pad(local.getDate())}`;
}

/** A running day number, so that days can be subtracted from each other. */
export function dayIndex(key: string): number {
  const [y, m, d] = parts(key);
  return Math.round(Date.UTC(y, m - 1, d) / DAY);
}

export function dateKeyFromIndex(index: number): string {
  const utc = new Date(index * DAY);
  return `${utc.getUTCFullYear()}-${pad(utc.getUTCMonth() + 1)}-${pad(utc.getUTCDate())}`;
}

/** True for a real calendar day written as "2026-11-30". */
export function isDateKey(value: unknown): value is string {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const [y, m, d] = parts(value);
  return y >= 1900 && m >= 1 && m <= 12 && d >= 1 && dateKeyFromIndex(dayIndex(value)) === value;
}

export function weekKeyOfDate(key: string): string {
  const [y, m, d] = parts(key);
  return weekKeyOf(new Date(y, m - 1, d));
}

const dayMonth = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const dayMonthYear = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
});

/** "30 Nov" */
export function shortDay(key: string): string {
  return dayMonth.format(new Date(dayIndex(key) * DAY));
}

/** "30 Nov 2026" */
export function longDay(key: string): string {
  return dayMonthYear.format(new Date(dayIndex(key) * DAY));
}

/** "Today", "Yesterday" or the date. */
export function relativeDay(key: string, todayKey: string): string {
  const diff = dayIndex(todayKey) - dayIndex(key);
  return diff === 0 ? 'Today' : diff === 1 ? 'Yesterday' : longDay(key);
}

/**
 * The body weight that applies to a training week: the latest entry up to the
 * end of that week. Weeks before the first entry use the first entry, so that
 * starting to log body weight does not make earlier weeks look lighter.
 * Returns 0 when nothing has been logged.
 */
export function bodyWeightByWeek(entries: BodyWeightEntry[]): (weekKey: string) => number {
  if (entries.length === 0) return () => 0;
  const sorted = entries
    .map((e) => ({ index: dayIndex(e.date), kg: e.kg }))
    .sort((a, b) => a.index - b.index);
  const cache = new Map<string, number>();
  return (weekKey) => {
    const known = cache.get(weekKey);
    if (known !== undefined) return known;
    const sunday = Math.round(weekStart(weekKey).getTime() / DAY) + 6;
    let kg = sorted[0].kg;
    for (const e of sorted) {
      if (e.index > sunday) break;
      kg = e.kg;
    }
    cache.set(weekKey, kg);
    return kg;
  };
}

export interface BodyWeightChange {
  latest: BodyWeightEntry;
  base: BodyWeightEntry;
  /** Signed difference in kilograms. */
  deltaKg: number;
  days: number;
}

const CHANGE_DAYS = 28;

/** Latest entry against the most recent one at least four weeks older (or the first one). */
export function bodyWeightChange(entries: BodyWeightEntry[]): BodyWeightChange | null {
  if (entries.length < 2) return null;
  const sorted = entries.toSorted((a, b) => a.date.localeCompare(b.date));
  const latest = sorted[sorted.length - 1];
  const at = dayIndex(latest.date);
  let base = sorted[0];
  for (let i = sorted.length - 2; i >= 0; i--) {
    if (at - dayIndex(sorted[i].date) >= CHANGE_DAYS) {
      base = sorted[i];
      break;
    }
  }
  return { latest, base, deltaKg: latest.kg - base.kg, days: at - dayIndex(base.date) };
}
