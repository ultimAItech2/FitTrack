import { describe, expect, it } from 'vitest';
import { reducer } from './state';
import { FIVE_DAY_SPLIT, templateDays } from './templates';
import { emptyState } from './types';

let n = 0;
const makeId = () => `id${++n}`;

describe('5-day split template', () => {
  it('has five named days with six exercises, all 3 sets of 8-12', () => {
    const days = templateDays(FIVE_DAY_SPLIT, makeId);
    expect(days.map((d) => d.name)).toEqual([
      'Chest & Triceps',
      'Back & Biceps',
      'Legs & Shoulders',
      'Upper Body',
      'Lower Body',
    ]);
    for (const day of days) {
      expect(day.exercises).toHaveLength(6);
      for (const e of day.exercises) {
        expect(e.targetSets).toBe(3);
        expect(e.targetReps).toBe('8-12');
      }
    }
    const ids = days.flatMap((d) => [d.id, ...d.exercises.map((e) => e.id)]);
    expect(new Set(ids).size).toBe(ids.length);
    const flagged = days.flatMap((d) => d.exercises).filter((e) => e.bodyweight).map((e) => e.name);
    expect(flagged).toEqual(['Dips', 'Pull-up']);
  });

  it('fills an empty plan', () => {
    const s = reducer(emptyState(), { type: 'loadPlan', days: templateDays(FIVE_DAY_SPLIT, makeId) });
    expect(s.plan.days).toHaveLength(5);
    expect(s.archived).toEqual([]);
  });

  it('replaces a plan but keeps logged history', () => {
    let s = reducer(emptyState(), { type: 'addDay', id: 'd1', name: 'Push' });
    s = reducer(s, {
      type: 'addExercise',
      dayId: 'd1',
      exercise: { id: 'e1', name: 'Bench', targetSets: 3, targetReps: '8', note: '' },
    });
    s = reducer(s, {
      type: 'addExercise',
      dayId: 'd1',
      exercise: { id: 'e2', name: 'Fly', targetSets: 3, targetReps: '12', note: '' },
    });
    s = reducer(s, {
      type: 'setSets',
      weekKey: '2026-W48',
      dayId: 'd1',
      exerciseId: 'e1',
      sets: [{ weight: 80, reps: 8 }],
      at: '2026-11-25T10:00:00.000Z',
    });
    const sessions = s.sessions;
    s = reducer(s, { type: 'loadPlan', days: templateDays(FIVE_DAY_SPLIT, makeId) });
    expect(s.plan.days.map((d) => d.name)[0]).toBe('Chest & Triceps');
    expect(s.sessions).toBe(sessions);
    expect(s.archived).toEqual([{ id: 'e1', name: 'Bench', dayName: 'Push' }]);
  });

  it('refuses an empty or oversized plan', () => {
    const s = emptyState();
    expect(reducer(s, { type: 'loadPlan', days: [] })).toBe(s);
    const eight = Array.from({ length: 8 }, (_, i) => ({ id: `x${i}`, name: `D${i}`, exercises: [] }));
    expect(reducer(s, { type: 'loadPlan', days: eight })).toBe(s);
  });
});
