import { describe, expect, it } from 'vitest';
import {
  bodyWeightByWeek,
  bodyWeightChange,
  dateKeyFromIndex,
  dateKeyOf,
  dayIndex,
  isDateKey,
  longDay,
  relativeDay,
  weekKeyOfDate,
} from './bodyweight';

describe('calendar days', () => {
  it('accepts real dates only', () => {
    expect(isDateKey('2026-11-30')).toBe(true);
    expect(isDateKey('2024-02-29')).toBe(true);
    expect(isDateKey('2026-02-29')).toBe(false);
    expect(isDateKey('2026-13-01')).toBe(false);
    expect(isDateKey('2026-1-1')).toBe(false);
    expect(isDateKey(20261130)).toBe(false);
  });

  it('counts days and converts back', () => {
    expect(dayIndex('2026-12-01') - dayIndex('2026-11-30')).toBe(1);
    expect(dayIndex('2027-01-01') - dayIndex('2026-01-01')).toBe(365);
    expect(dateKeyFromIndex(dayIndex('2026-03-29'))).toBe('2026-03-29');
    expect(dateKeyOf(new Date(2026, 10, 30, 23, 59))).toBe('2026-11-30');
  });

  it('knows the training week of a day', () => {
    expect(weekKeyOfDate('2026-11-30')).toBe('2026-W49');
    expect(weekKeyOfDate('2026-11-29')).toBe('2026-W48');
  });

  it('formats days', () => {
    expect(longDay('2026-11-30')).toBe('30 Nov 2026');
    expect(relativeDay('2026-11-30', '2026-11-30')).toBe('Today');
    expect(relativeDay('2026-11-29', '2026-11-30')).toBe('Yesterday');
    expect(relativeDay('2026-11-20', '2026-11-30')).toBe('20 Nov 2026');
  });
});

describe('body weight per week', () => {
  const entries = [
    { date: '2026-11-18', kg: 81 }, // Wednesday of W47
    { date: '2026-11-29', kg: 80 }, // Sunday of W48
    { date: '2026-11-30', kg: 79.5 }, // Monday of W49
  ];
  const at = bodyWeightByWeek(entries);

  it('uses the latest entry up to the end of the week', () => {
    expect(at('2026-W47')).toBe(81);
    expect(at('2026-W48')).toBe(80);
    expect(at('2026-W49')).toBe(79.5);
    expect(at('2027-W05')).toBe(79.5);
  });

  it('uses the first entry for weeks before it', () => {
    expect(at('2026-W40')).toBe(81);
  });

  it('is zero when nothing is logged', () => {
    expect(bodyWeightByWeek([])('2026-W48')).toBe(0);
  });
});

describe('body weight change', () => {
  it('needs two entries', () => {
    expect(bodyWeightChange([])).toBeNull();
    expect(bodyWeightChange([{ date: '2026-11-30', kg: 80 }])).toBeNull();
  });

  it('compares with the entry at least four weeks back', () => {
    const change = bodyWeightChange([
      { date: '2026-10-01', kg: 84 },
      { date: '2026-10-30', kg: 83 },
      { date: '2026-11-20', kg: 82 },
      { date: '2026-11-30', kg: 81.5 },
    ]);
    expect(change?.base.date).toBe('2026-10-30');
    expect(change?.deltaKg).toBeCloseTo(-1.5, 6);
    expect(change?.days).toBe(31);
  });

  it('falls back to the first entry for short histories', () => {
    const change = bodyWeightChange([
      { date: '2026-11-25', kg: 80 },
      { date: '2026-11-30', kg: 80.6 },
    ]);
    expect(change?.base.date).toBe('2026-11-25');
    expect(change?.deltaKg).toBeCloseTo(0.6, 6);
  });
});
