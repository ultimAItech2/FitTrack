// Weeks are ISO weeks (Monday to Sunday), identified as "2026-W48".
// All arithmetic is done on UTC dates built from local calendar days, so
// daylight-saving changes cannot shift a week boundary.

const DAY = 86_400_000;
const WEEK = 7 * DAY;
/** 1970-01-05 was a Monday, so every Monday is 4 days past a multiple of a week. */
const MONDAY_OFFSET = 4 * DAY;

function keyFromUtc(utc: Date): string {
  const d = new Date(utc.getTime());
  const dayNum = d.getUTCDay() || 7;
  d.setUTCDate(d.getUTCDate() + 4 - dayNum); // Thursday decides the ISO year
  const yearStart = Date.UTC(d.getUTCFullYear(), 0, 1);
  const week = Math.ceil(((d.getTime() - yearStart) / DAY + 1) / 7);
  return `${d.getUTCFullYear()}-W${String(week).padStart(2, '0')}`;
}

export function weekKeyOf(local: Date): string {
  return keyFromUtc(new Date(Date.UTC(local.getFullYear(), local.getMonth(), local.getDate())));
}

export function isWeekKey(value: unknown): value is string {
  if (typeof value !== 'string' || !/^\d{4}-W\d{2}$/.test(value)) return false;
  const week = Number(value.slice(6));
  return week >= 1 && week <= 53 && keyFromUtc(weekStart(value)) === value;
}

/** Monday of the week, as a UTC-midnight date. */
export function weekStart(key: string): Date {
  const year = Number(key.slice(0, 4));
  const week = Number(key.slice(6));
  const jan4 = new Date(Date.UTC(year, 0, 4));
  const dayNum = jan4.getUTCDay() || 7;
  return new Date(jan4.getTime() + (1 - dayNum + (week - 1) * 7) * DAY);
}

/** A running week number, so that weeks can be subtracted from each other. */
export function weekIndex(key: string): number {
  return Math.floor(weekStart(key).getTime() / WEEK);
}

export function weekKeyFromIndex(index: number): string {
  return keyFromUtc(new Date(index * WEEK + MONDAY_OFFSET));
}

export function addWeeks(key: string, n: number): string {
  return weekKeyFromIndex(weekIndex(key) + n);
}

export function weekNumber(key: string): number {
  return Number(key.slice(6));
}

const dayMonth = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const dayOnly = new Intl.DateTimeFormat('en-GB', { day: 'numeric', timeZone: 'UTC' });
const dayMonthYear = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
});

/** "23 Nov" – the Monday of the week. */
export function weekShortDate(key: string): string {
  return dayMonth.format(weekStart(key));
}

export function weekLongDate(key: string): string {
  return dayMonthYear.format(weekStart(key));
}

/** "23–29 Nov" or "30 Nov – 6 Dec". */
export function weekRange(key: string): string {
  const start = weekStart(key);
  const end = new Date(start.getTime() + 6 * DAY);
  if (start.getUTCMonth() === end.getUTCMonth()) {
    return `${dayOnly.format(start)}–${dayMonth.format(end)}`;
  }
  return `${dayMonth.format(start)} – ${dayMonth.format(end)}`;
}

/** "This week", "Last week" or "3 weeks ago". */
export function relativeWeek(key: string, currentKey: string): string {
  const diff = weekIndex(currentKey) - weekIndex(key);
  if (diff === 0) return 'This week';
  if (diff === 1) return 'Last week';
  if (diff > 1) return `${diff} weeks ago`;
  return diff === -1 ? 'Next week' : `In ${-diff} weeks`;
}
