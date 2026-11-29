import { describe, expect, it } from 'vitest';
import {
  addWeeks,
  isWeekKey,
  relativeWeek,
  weekIndex,
  weekKeyFromIndex,
  weekKeyOf,
  weekRange,
  weekStart,
} from './weeks';

describe('week keys', () => {
  it('uses ISO weeks, Monday to Sunday', () => {
    expect(weekKeyOf(new Date(2026, 10, 29))).toBe('2026-W48'); // Sunday
    expect(weekKeyOf(new Date(2026, 10, 30))).toBe('2026-W49'); // Monday
    expect(weekKeyOf(new Date(2026, 10, 23))).toBe('2026-W48'); // Monday
  });

  it('handles year boundaries', () => {
    expect(weekKeyOf(new Date(2027, 0, 1))).toBe('2026-W53'); // Friday in week 53 of 2026
    expect(weekKeyOf(new Date(2024, 11, 30))).toBe('2025-W01');
    expect(weekKeyOf(new Date(2021, 0, 3))).toBe('2020-W53');
  });

  it('finds the Monday of a week', () => {
    expect(weekStart('2026-W48').toISOString().slice(0, 10)).toBe('2026-11-23');
    expect(weekStart('2025-W01').toISOString().slice(0, 10)).toBe('2024-12-30');
  });

  it('steps across years in both directions', () => {
    expect(addWeeks('2026-W53', 1)).toBe('2027-W01');
    expect(addWeeks('2027-W01', -1)).toBe('2026-W53');
    expect(addWeeks('2026-W48', -48)).toBe('2025-W52');
  });

  it('round-trips through the running index', () => {
    for (const key of ['2020-W53', '2024-W01', '2026-W48', '2026-W53', '2027-W01']) {
      expect(weekKeyFromIndex(weekIndex(key))).toBe(key);
    }
    expect(weekIndex('2027-W01') - weekIndex('2026-W48')).toBe(6);
  });

  it('validates keys', () => {
    expect(isWeekKey('2026-W48')).toBe(true);
    expect(isWeekKey('2026-W53')).toBe(true);
    expect(isWeekKey('2025-W53')).toBe(false); // 2025 has 52 weeks
    expect(isWeekKey('2026-W00')).toBe(false);
    expect(isWeekKey('2026-48')).toBe(false);
    expect(isWeekKey(48)).toBe(false);
  });

  it('formats ranges and relative labels', () => {
    expect(weekRange('2026-W48')).toBe('23–29 Nov');
    expect(weekRange('2026-W49')).toBe('30 Nov – 6 Dec');
    expect(relativeWeek('2026-W48', '2026-W48')).toBe('This week');
    expect(relativeWeek('2026-W47', '2026-W48')).toBe('Last week');
    expect(relativeWeek('2026-W45', '2026-W48')).toBe('3 weeks ago');
  });
});
