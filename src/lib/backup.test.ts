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

describe('newer data', () => {
  function full(): AppState {
    let s = sample();
    s = reducer(s, {
      type: 'addExercise',
      dayId: 'd1',
      exercise: { id: 'e2', name: 'Dips', targetSets: 3, targetReps: '8-12', note: '', restSeconds: 120, bodyweight: true },
    });
    s = reducer(s, {
      type: 'addExtra',
      weekKey: '2026-W48',
      dayId: 'd1',
      exercise: { id: 'x1', name: 'Dumbbell press', targetSets: 3, targetReps: '10', note: '', replaces: 'e1' },
      at: '2026-11-29T10:05:00.000Z',
    });
    s = reducer(s, { type: 'setBodyWeight', date: '2026-11-29', kg: 80.4 });
    s = reducer(s, { type: 'setBodyWeight', date: '2026-11-22', kg: 81 });
    return reducer(s, { type: 'setSettings', settings: { restSeconds: 150, restSound: false } });
  }

  it('round-trips rest times, body weight and one-off exercises', () => {
    const s = full();
    expect(s.bodyWeights.map((b) => b.date)).toEqual(['2026-11-22', '2026-11-29']);
    expect(parseBackup(serialize(s))).toEqual(s);
  });

  it('reads a backup from before these existed', () => {
    const old = JSON.parse(serialize(sample()));
    delete old.bodyWeights;
    delete old.settings.restSeconds;
    delete old.settings.restSound;
    const s = parseBackup(JSON.stringify(old));
    expect(s.bodyWeights).toEqual([]);
    expect(s.settings).toEqual({ unit: 'lb', theme: 'dark', restSeconds: 90, restSound: true });
  });

  it('drops broken body weights and keeps one per day', () => {
    const raw = JSON.parse(serialize(sample()));
    raw.bodyWeights = [
      { date: '2026-11-29', kg: 80 },
      { date: '2026-11-29', kg: 81 },
      { date: '2026-02-30', kg: 80 },
      { date: '2026-11-28', kg: -3 },
      { date: '2026-11-27', kg: 'heavy' },
      { date: '2026-11-20', kg: 82 },
      'nonsense',
    ];
    expect(parseBackup(JSON.stringify(raw)).bodyWeights).toEqual([
      { date: '2026-11-20', kg: 82 },
      { date: '2026-11-29', kg: 81 },
    ]);
  });

  it('keeps a day that only has a one-off exercise and nothing logged yet', () => {
    let s = emptyState();
    s = reducer(s, { type: 'addDay', id: 'd1', name: 'Push' });
    s = reducer(s, {
      type: 'addExtra',
      weekKey: '2026-W48',
      dayId: 'd1',
      exercise: { id: 'x1', name: 'Face pulls', targetSets: 2, targetReps: '', note: '' },
      at: '2026-11-29T10:05:00.000Z',
    });
    expect(parseBackup(serialize(s)).sessions['2026-W48|d1'].extras).toHaveLength(1);
  });
});

describe('one-off exercises', () => {
  const at = '2026-11-29T10:00:00.000Z';
  const where = { weekKey: '2026-W48', dayId: 'd1' };
  const extra = (id: string, name: string, replaces?: string) => ({
    id,
    name,
    targetSets: 3,
    targetReps: '',
    note: '',
    ...(replaces ? { replaces } : {}),
  });

  it('adds and removes them together with their sets', () => {
    let s = sample();
    s = reducer(s, { type: 'addExtra', ...where, exercise: extra('x1', 'Face pulls'), at });
    s = reducer(s, { type: 'setSets', ...where, exerciseId: 'x1', sets: [{ weight: 20, reps: 15 }], at });
    expect(s.sessions['2026-W48|d1'].extras).toHaveLength(1);
    expect(s.sessions['2026-W48|d1'].entries.x1).toHaveLength(1);
    s = reducer(s, { type: 'removeExtra', ...where, exerciseId: 'x1', at });
    expect(s.sessions['2026-W48|d1'].extras).toBeUndefined();
    expect(s.sessions['2026-W48|d1'].entries).toEqual({ e1: expect.any(Array) });
  });

  it('allows one stand-in per planned exercise', () => {
    let s = sample();
    s = reducer(s, { type: 'addExtra', ...where, exercise: extra('x1', 'Dumbbell press', 'e1'), at });
    s = reducer(s, { type: 'addExtra', ...where, exercise: extra('x2', 'Machine press', 'e1'), at });
    expect(s.sessions['2026-W48|d1'].extras?.map((e) => e.id)).toEqual(['x1']);
  });

  it('keeps them when logged sets are cleared, and drops the day once both are gone', () => {
    let s = emptyState();
    s = reducer(s, { type: 'addDay', id: 'd1', name: 'Push' });
    s = reducer(s, { type: 'addExtra', ...where, exercise: extra('x1', 'Face pulls'), at });
    s = reducer(s, { type: 'setSets', ...where, exerciseId: 'x1', sets: [{ weight: 20, reps: 15 }], at });
    s = reducer(s, { type: 'setSets', ...where, exerciseId: 'x1', sets: [{ weight: null, reps: null }], at });
    expect(s.sessions['2026-W48|d1'].extras).toHaveLength(1);
    s = reducer(s, { type: 'removeExtra', ...where, exerciseId: 'x1', at });
    expect(s.sessions).toEqual({});
  });

  it('disappear when their history is deleted', () => {
    let s = sample();
    s = reducer(s, { type: 'addExtra', ...where, exercise: extra('x1', 'Face pulls'), at });
    s = reducer(s, { type: 'setSets', ...where, exerciseId: 'x1', sets: [{ weight: 20, reps: 15 }], at });
    s = reducer(s, { type: 'deleteHistory', exerciseIds: ['x1'] });
    expect(s.sessions['2026-W48|d1'].extras).toBeUndefined();
    expect(Object.keys(s.sessions['2026-W48|d1'].entries)).toEqual(['e1']);
  });
});

describe('body weight entries', () => {
  it('keeps one per day, oldest first', () => {
    let s = emptyState();
    s = reducer(s, { type: 'setBodyWeight', date: '2026-11-29', kg: 80 });
    s = reducer(s, { type: 'setBodyWeight', date: '2026-11-20', kg: 81 });
    s = reducer(s, { type: 'setBodyWeight', date: '2026-11-29', kg: 79.8 });
    expect(s.bodyWeights).toEqual([
      { date: '2026-11-20', kg: 81 },
      { date: '2026-11-29', kg: 79.8 },
    ]);
    s = reducer(s, { type: 'deleteBodyWeight', date: '2026-11-20' });
    expect(s.bodyWeights).toEqual([{ date: '2026-11-29', kg: 79.8 }]);
  });

  it('are removed by "delete everything"', () => {
    let s = reducer(emptyState(), { type: 'setBodyWeight', date: '2026-11-29', kg: 80 });
    s = reducer(s, { type: 'reset' });
    expect(s.bodyWeights).toEqual([]);
  });
});

