import { describe, expect, it } from 'vitest';
import { BackupError, parseBackup, serialize } from './backup';
import { reducer } from './state';
import { emptyState, MAX_DAYS, type AppState } from './types';

function sample(): AppState {
  let s = emptyState();
  s = reducer(s, { type: 'addDay', id: 'd1', name: 'Push' });
  s = reducer(s, {
    type: 'addExercise',
    dayId: 'd1',
    exercise: { id: 'e1', name: 'Bench press', targetSets: 3, targetReps: '8', note: '' },
  });
  s = reducer(s, {
    type: 'setSets',
    weekKey: '2026-W48',
    dayId: 'd1',
    exerciseId: 'e1',
    sets: [
      { weight: 80, reps: 8 },
      { weight: 80, reps: null },
    ],
    at: '2026-11-29T10:00:00.000Z',
  });
  return reducer(s, { type: 'setSettings', settings: { unit: 'lb', theme: 'dark' } });
}

describe('backup', () => {
  it('round-trips a state unchanged', () => {
    const s = sample();
    expect(parseBackup(serialize(s))).toEqual(s);
  });

  it('rejects files that are not backups', () => {
    expect(() => parseBackup('not json')).toThrow(BackupError);
    expect(() => parseBackup('[]')).toThrow(BackupError);
    expect(() => parseBackup('{"hello":"world"}')).toThrow(BackupError);
    expect(() => parseBackup(JSON.stringify({ ...sample(), version: 2 }))).toThrow(/newer version/);
  });

  it('drops broken records instead of failing', () => {
    const raw = JSON.parse(serialize(sample()));
    raw.plan.days.push({ name: 'no id' }, null);
    raw.sessions.bad = { weekKey: 'nonsense', dayId: 'd1', entries: {} };
    raw.sessions['2026-W48|d1'].entries.e1.push({ weight: -5, reps: 'x' }, 'junk');
    raw.settings.unit = 'stone';
    const s = parseBackup(JSON.stringify(raw));
    expect(s.plan.days).toHaveLength(1);
    expect(Object.keys(s.sessions)).toEqual(['2026-W48|d1']);
    expect(s.sessions['2026-W48|d1'].entries.e1).toEqual([
      { weight: 80, reps: 8 },
      { weight: 80, reps: null },
      { weight: null, reps: null },
    ]);
    expect(s.settings.unit).toBe('kg');
  });

  it('never loads more than seven days', () => {
    const raw = JSON.parse(serialize(sample()));
    raw.plan.days = Array.from({ length: 10 }, (_, i) => ({ id: `d${i}`, name: `Day ${i}`, exercises: [] }));
    expect(parseBackup(JSON.stringify(raw)).plan.days).toHaveLength(MAX_DAYS);
  });
});

describe('plan rules', () => {
  it('allows between one and seven days', () => {
    let s = emptyState();
    for (let i = 0; i < 9; i++) s = reducer(s, { type: 'addDay', id: `d${i}`, name: `Day ${i + 1}` });
    expect(s.plan.days).toHaveLength(7);
    for (let i = 0; i < 9; i++) s = reducer(s, { type: 'deleteDay', dayId: `d${i}`, deleteHistory: true });
    expect(s.plan.days).toHaveLength(1);
  });

  it('edits, reorders and removes exercises', () => {
    let s = sample();
    s = reducer(s, {
      type: 'addExercise',
      dayId: 'd1',
      exercise: { id: 'e2', name: 'Fly', targetSets: 2, targetReps: '12', note: '' },
    });
    s = reducer(s, { type: 'moveExercise', dayId: 'd1', exerciseId: 'e2', dir: -1 });
    expect(s.plan.days[0].exercises.map((e) => e.id)).toEqual(['e2', 'e1']);
    s = reducer(s, {
      type: 'updateExercise',
      dayId: 'd1',
      exercise: { id: 'e2', name: 'Cable fly', targetSets: 4, targetReps: '15', note: 'slow' },
    });
    expect(s.plan.days[0].exercises[0]).toMatchObject({ name: 'Cable fly', targetSets: 4 });
    s = reducer(s, { type: 'deleteExercise', dayId: 'd1', exerciseId: 'e2', deleteHistory: false });
    expect(s.plan.days[0].exercises.map((e) => e.id)).toEqual(['e1']);
    expect(s.archived).toEqual([]); // nothing was logged for it
  });

  it('removes a session once its last set is cleared', () => {
    let s = sample();
    s = reducer(s, {
      type: 'setSets',
      weekKey: '2026-W48',
      dayId: 'd1',
      exerciseId: 'e1',
      sets: [{ weight: null, reps: null }],
      at: 'x',
    });
    expect(s.sessions).toEqual({});
  });
});
