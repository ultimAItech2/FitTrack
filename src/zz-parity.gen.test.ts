// Temporary: dumps the results of the TypeScript logic as fixtures for the Kotlin port. Not committed.
import { mkdirSync, writeFileSync } from 'node:fs';
import { it } from 'vitest';
import * as A from './lib/analysis';
import { parseBackup, serialize } from './lib/backup';
import * as B from './lib/bodyweight';
import { nextStep, nextWeight, parseTarget } from './lib/suggest';
import { reducer } from './lib/state';
import { FIVE_DAY_SPLIT, templateDays } from './lib/templates';
import { emptyState, type AppState, type Exercise, type SetEntry, type Unit } from './lib/types';
import * as U from './lib/units';
import * as W from './lib/weeks';
import { niceTicks } from './components/chart';

const OUT = 'app/src/test/resources/parity';

function rng(seed: number) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 2 ** 32;
  };
}

const NOW = '2026-W48';

function build(seed: number, unit: Unit): AppState {
  const r = rng(seed);
  let s = emptyState();
  s = reducer(s, { type: 'setSettings', settings: { unit, restSeconds: 75 } });
  const days = [
    ['push', 'Push'],
    ['pull', 'Pull'],
    ['legs', 'Legs'],
  ];
  for (const [id, name] of days) s = reducer(s, { type: 'addDay', id, name });
  const ex = (id: string, name: string, extra: Partial<Exercise> = {}): Exercise => ({
    id,
    name,
    targetSets: 3,
    targetReps: '8-12',
    note: '',
    ...extra,
  });
  const plan: [string, Exercise][] = [
    ['push', ex('bench', 'Bench press', { restSeconds: 120 })],
    ['push', ex('ohp', 'Overhead press', { targetReps: '6' })],
    ['push', ex('dips', 'Dips', { bodyweight: true, targetReps: 'AMRAP' })],
    ['pull', ex('pullup', 'Pull-up', { bodyweight: true })],
    ['pull', ex('row', 'Barbell row', { targetSets: 4, note: 'Strict' })],
    ['pull', ex('curl', 'Curl', { targetReps: '10 to 15 reps' })],
    ['legs', ex('squat', 'Squat', { restSeconds: 0 })],
    ['legs', ex('rdl', 'Romanian deadlift')],
    ['legs', ex('bench-legs', '  bench   PRESS ')],
  ];
  for (const [dayId, e] of plan) s = reducer(s, { type: 'addExercise', dayId, exercise: e });
  // An exercise that left the plan with history, and one that never had any.
  s = reducer(s, { type: 'addExercise', dayId: 'legs', exercise: ex('lunge', 'Lunge') });
  s = reducer(s, { type: 'addExercise', dayId: 'legs', exercise: ex('calf', 'Calf raise') });

  const base: Record<string, number> = {
    bench: 60,
    ohp: 40,
    dips: 0,
    pullup: 0,
    row: 50,
    curl: 12.5,
    squat: 80,
    rdl: 70,
    'bench-legs': 55,
    lunge: 20,
  };
  const at = (week: number, day: number) =>
    new Date(Date.UTC(2026, 0, 1) + week * 7 * 86400000 + day * 3600000 + Math.floor(r() * 1000) * 1000).toISOString();
  for (let w = 14; w >= 0; w--) {
    const weekKey = W.addWeeks(NOW, -w);
    days.forEach(([dayId], di) => {
      if (r() < 0.25) return; // skipped day
      for (const [d, e] of plan.concat([['legs', ex('lunge', 'Lunge')]])) {
        if (d !== dayId || r() < 0.15) continue;
        if (e.id === 'lunge' && w < 6) continue;
        const kg = base[e.id];
        const sets: SetEntry[] = [];
        const n = e.targetSets + (r() < 0.2 ? 1 : 0) - (r() < 0.2 ? 1 : 0);
        for (let i = 0; i < n; i++) {
          const prog = Math.floor((14 - w) / 3) * 2.5;
          const weight = kg === 0 ? (r() < 0.2 ? 5 : null) : Math.max(0, kg + prog + (r() < 0.3 ? -2.5 : 0));
          const reps = r() < 0.07 ? null : 5 + Math.floor(r() * 9);
          sets.push({ weight: r() < 0.03 ? null : weight, reps });
        }
        if (r() < 0.1) sets.push({ weight: null, reps: null });
        s = reducer(s, { type: 'setSets', weekKey, dayId, exerciseId: e.id, sets, at: at(14 - w, di) });
      }
      // One-off exercises: a swap and an extra now and then.
      if (dayId === 'pull' && w % 4 === 1) {
        s = reducer(s, {
          type: 'addExtra',
          weekKey,
          dayId,
          exercise: { ...ex(`chin-${w}`, 'Chin-up', { bodyweight: true }), replaces: 'pullup' },
          at: at(14 - w, di),
        });
        s = reducer(s, {
          type: 'setSets',
          weekKey,
          dayId,
          exerciseId: `chin-${w}`,
          sets: [
            { weight: null, reps: 6 + (w % 3) },
            { weight: 2.5, reps: 5 },
          ],
          at: at(14 - w, di),
        });
      }
      if (dayId === 'push' && w % 5 === 0) {
        s = reducer(s, {
          type: 'addExtra',
          weekKey,
          dayId,
          exercise: ex(`fly-${w}`, 'Cable fly', { targetReps: '12' }),
          at: at(14 - w, di),
        });
        s = reducer(s, {
          type: 'setSets',
          weekKey,
          dayId,
          exerciseId: `fly-${w}`,
          sets: [
            { weight: 15, reps: 12 },
            { weight: 15, reps: 11 },
          ],
          at: at(14 - w, di),
        });
      }
    });
  }
  s = reducer(s, { type: 'deleteExercise', dayId: 'legs', exerciseId: 'lunge', deleteHistory: false });
  s = reducer(s, { type: 'deleteExercise', dayId: 'legs', exerciseId: 'calf', deleteHistory: false });
  for (let d = 0; d < 90; d += 3 + Math.floor(r() * 6)) {
    const date = B.dateKeyFromIndex(B.dayIndex('2026-11-26') - d);
    s = reducer(s, { type: 'setBodyWeight', date, kg: Math.round((82 - d / 30 + r()) * 10) / 10 });
  }
  return s;
}

function outputs(s: AppState) {
  const unit = s.settings.unit;
  const progress = A.buildProgress(s);
  const weeks = [-1, 0, 1, 2, 3, 6, 10, 13, 20].map((n) => W.addWeeks(NOW, -n));
  const allIds = [
    ...s.plan.days.flatMap((d) => d.exercises.map((e) => e.id)),
    ...s.archived.map((a) => a.id),
    'chin-1',
    'fly-5',
    'missing',
  ];
  return {
    progress: progress.map((p) => ({
      ...p,
      trend: A.trendOf(p),
      weeksSinceBest: A.weeksSinceBest(p),
      records: A.recordsOf(p),
      weekOverWeek: A.weekOverWeek(p),
    })),
    recordEvents: A.recordEvents(progress),
    summaries: weeks.map((w) => A.summarize(s, w)),
    insights: weeks.map((w) =>
      A.buildInsights(progress, A.summarize(s, w), (kg) => `${U.formatWeight(kg, unit)} ${unit}`),
    ),
    lastWorkout: A.lastWorkout(s),
    workoutsInWeek: weeks.map((w) => A.workoutsInWeek(s, w)),
    dayStatus: weeks.map((w) => s.plan.days.map((d) => A.dayStatus(s, w, d))),
    sessionSlots: Object.values(s.sessions).map((session) => {
      const day = s.plan.days.find((d) => d.id === session.dayId)!;
      return A.sessionSlots(day, session);
    }),
    lastPerformance: weeks.map((w) => allIds.map((id) => A.lastPerformance(s, id, w))),
    templates: A.exerciseTemplates(s),
    sessionTrained: Object.values(s.sessions).map((x) => A.sessionTrained(x)),
    sessionVolume: Object.values(s.sessions).map((x) => A.sessionVolume(x, A.loadsOf(s))),
    bodyWeightChange: B.bodyWeightChange(s.bodyWeights),
    bodyWeightByWeek: weeks.concat(['2026-W30']).map((w) => B.bodyWeightByWeek(s.bodyWeights)(w)),
    serialized: serialize(s),
  };
}

function suggestCases() {
  const targets = ['8', '8-12', '8–12', ' 8 — 12 reps', '12 to 8', 'AMRAP', '0-5', '', '5 rep', '1000'];
  const prevs = [
    [],
    [{ weight: 60, reps: 12 }],
    [
      { weight: 60, reps: 12 },
      { weight: 60, reps: 12 },
    ],
    [
      { weight: 60, reps: 12 },
      { weight: 60, reps: 12 },
      { weight: 60, reps: 13 },
    ],
    [
      { weight: 60, reps: 12 },
      { weight: 62.5, reps: 12 },
      { weight: 60, reps: 12 },
    ],
    [
      { weight: 0, reps: 12 },
      { weight: 0, reps: 12 },
      { weight: 0, reps: 12 },
    ],
    [
      { weight: 0, reps: 7 },
      { weight: 0, reps: 9 },
    ],
    [
      { weight: 8, reps: 9 },
      { weight: 8, reps: 10 },
      { weight: 8, reps: 6 },
    ],
    [
      { weight: 9.07, reps: 10 },
      { weight: 9.07, reps: 10 },
      { weight: 9.07, reps: 10 },
    ],
    [
      { weight: 100, reps: 9 },
      { weight: 95, reps: 9 },
    ],
  ];
  const out = [];
  for (const unit of ['kg', 'lb'] as Unit[]) {
    for (const reps of targets) {
      for (const sets of [2, 3]) {
        for (const prev of prevs) {
          out.push({
            unit,
            targetReps: reps,
            targetSets: sets,
            previous: prev,
            result: nextStep({ targetSets: sets, targetReps: reps }, prev, unit),
          });
        }
      }
    }
  }
  return {
    cases: out,
    parseTarget: targets.map((t) => ({ text: t, result: parseTarget(t) })),
    nextWeight: [0, 5, 9, 10, 10.5, 20, 60, 61.23, 9.07, 100].flatMap((kg) =>
      (['kg', 'lb'] as Unit[]).map((unit) => ({ kg, unit, result: nextWeight(kg, unit) })),
    ),
  };
}

function formatCases() {
  const nums = [0, 0.004, 0.005, 0.1, 1, 2.5, 9.999, 12.95, 82.5, 99.995, 100, 1284, 9999, 10000, 12949, 12950, 99999,
    999949, 999950, 1000000, 4250000, 123456789, -1, -0.04, -0.05, -12.95, -12345, 1 / 3, 45.359237];
  const out = nums.map((n) => ({
    n,
    weightKg: U.formatWeight(n, 'kg'),
    weightLb: U.formatWeight(n, 'lb'),
    weightKg1: U.formatWeight(n, 'kg', 1),
    weightLb1: U.formatWeight(n, 'lb', 1),
    signedKg: U.formatSignedWeight(n, 'kg'),
    signedLb: U.formatSignedWeight(n, 'lb'),
    int: U.formatInt(n),
    compact: U.formatCompact(n),
    pct: U.formatPct(n),
    toLb: U.toDisplay(n, 'lb'),
    fromLb: U.fromDisplay(n, 'lb'),
  }));
  const parse = ['', ' ', '82.5', '82,5', ' 7 ', '-1', 'abc', '1e3', '0', '.5', '5.', 'Infinity', '0x10', '1,000'].map(
    (t) => ({ text: t, result: U.parseNumber(t) }),
  );
  const ticks = [
    [0, 1, 3],
    [0, 1234, 3],
    [0, 999.9, 3],
    [55, 62.5, 3],
    [80, 80, 3],
    [0, 0, 3],
    [-3, 7, 4],
    [0.001, 0.009, 3],
    [8, 14, 3],
    [12000, 48500, 3],
    [93.3, 117.1, 3],
  ].map(([min, max, count]) => ({ min, max, count, result: niceTicks(min, max, count) }));
  return { numbers: out, parse, ticks };
}

function weekCases() {
  const keys = ['2026-W48', '2026-W01', '2020-W53', '2021-W53', '2027-W52', '2026-W00', '2026-W54', '26-W01', 'x', '2015-W53',
    '2024-W01', '2025-W01', '2026-W09', '2026-W36', '2026-W40', '2026-W49', '2026-W53'];
  const valid = keys.filter((k) => W.isWeekKey(k));
  return {
    isWeekKey: keys.map((k) => ({ key: k, result: W.isWeekKey(k) })),
    weeks: valid.map((k) => ({
      key: k,
      start: W.weekStart(k).toISOString().slice(0, 10),
      index: W.weekIndex(k),
      fromIndex: W.weekKeyFromIndex(W.weekIndex(k)),
      plus1: W.addWeeks(k, 1),
      minus60: W.addWeeks(k, -60),
      number: W.weekNumber(k),
      short: W.weekShortDate(k),
      long: W.weekLongDate(k),
      range: W.weekRange(k),
      relative: [-3, -1, 0, 1, 2, 7].map((n) => W.relativeWeek(W.addWeeks(k, n), k)),
    })),
    dates: ['2026-11-30', '2026-01-01', '2025-12-29', '2027-01-03', '2024-02-29', '2020-12-31', '2021-01-03',
      '2026-09-07'].map((d) => ({
      date: d,
      week: W.weekKeyOf(new Date(Number(d.slice(0, 4)), Number(d.slice(5, 7)) - 1, Number(d.slice(8, 10)))),
      weekOfDate: B.weekKeyOfDate(d),
      dayIndex: B.dayIndex(d),
      back: B.dateKeyFromIndex(B.dayIndex(d)),
      short: B.shortDay(d),
      long: B.longDay(d),
      relative: [0, 1, 2, 40].map((n) => B.relativeDay(d, B.dateKeyFromIndex(B.dayIndex(d) + n))),
    })),
    isDateKey: ['2026-11-30', '2026-02-29', '2024-02-29', '1899-12-31', '2026-13-01', '2026-1-1', 'x', '2026-04-31'].map(
      (d) => ({ date: d, result: B.isDateKey(d) }),
    ),
  };
}

function backupCases() {
  const inputs = [
    '{',
    '[]',
    '{"plan":{}}',
    '{"version":2,"plan":{"days":[]}}',
    '{"plan":{"days":[]}}',
    JSON.stringify({
      version: 1,
      plan: {
        days: [
          { id: 'a', name: 'A'.repeat(250), exercises: [{ id: 'x', name: 5, targetSets: 40, targetReps: 8, note: null, restSeconds: 9999, bodyweight: 'yes' }, { id: '' }, null, { id: 'y', targetSets: 0, restSeconds: -5 }, { id: 'z', targetSets: 2.6, restSeconds: 89.6, bodyweight: true }] },
          { id: 'a', name: 'dupe', exercises: [] },
          { id: 'b', exercises: 'nope' },
          { name: 'no id' },
          ...Array.from({ length: 8 }, (_, i) => ({ id: `d${i}`, name: `D${i}`, exercises: [] })),
        ],
      },
      sessions: {
        weird: { weekKey: '2026-W48', dayId: 'a', updatedAt: 7, entries: { x: [{ weight: 80, reps: 8 }, { weight: -1, reps: '8' }, 'bad', { weight: null, reps: null }], y: [], z: 'no' } },
        bad: { weekKey: '2026-W60', dayId: 'a', entries: { x: [{ weight: 1, reps: 1 }] } },
        empty: { weekKey: '2026-W47', dayId: 'a', entries: {} },
        extrasOnly: { weekKey: '2026-W46', dayId: 'b', updatedAt: '2026-11-11T10:00:00.000Z', entries: {}, extras: [{ id: 'e1', name: 'Fly', targetSets: 3, targetReps: '12', note: '', replaces: '' }, { id: 'e1', name: 'Dupe' }, { id: 'e2', name: 'Chin', replaces: 'x', bodyweight: true }] },
        long: { weekKey: '2026-W45', dayId: 'a', entries: { x: Array.from({ length: 40 }, (_, i) => ({ weight: i, reps: 1 })) } },
      },
      archived: [{ id: 'old', name: 'Old', dayName: 'Legs', bodyweight: true }, { id: '' }, 'x', { id: 'old2' }],
      bodyWeights: [{ date: '2026-11-30', kg: 80 }, { date: '2026-11-29', kg: 81 }, { date: '2026-11-30', kg: 79.5 }, { date: '2026-02-30', kg: 70 }, { date: '2026-11-01', kg: 0 }, { date: '2026-11-02', kg: 1001 }, { date: '2026-11-03', kg: '80' }],
      settings: { unit: 'lb', theme: 'dark', restSeconds: 30.4, restSound: false },
    }),
    JSON.stringify({ plan: { days: [] }, settings: { unit: 'stone', theme: 'blue', restSeconds: 'x', restSound: 1 } }),
    JSON.stringify({ plan: { days: [{ id: 'q', name: 'Tab\t"quote" \\ \u0001 ü 💪  ', exercises: [] }] } }),
  ];
  return inputs.map((json) => {
    try {
      return { json, ok: serialize(parseBackup(json)) };
    } catch (e) {
      return { json, error: (e as Error).message };
    }
  });
}

function reducerCases() {
  // A scripted sequence of actions with the state after each step.
  let s = emptyState();
  const steps: { action: unknown; state: string }[] = [];
  const run = (action: Parameters<typeof reducer>[1]) => {
    s = reducer(s, action);
    steps.push({ action, state: serialize(s) });
  };
  const ex = (id: string, name: string): Exercise => ({ id, name, targetSets: 3, targetReps: '8', note: '' });
  run({ type: 'addDay', id: 'd1', name: 'One' });
  run({ type: 'addDay', id: 'd2', name: 'Two' });
  run({ type: 'addExercise', dayId: 'd1', exercise: ex('a', 'A') });
  run({ type: 'addExercise', dayId: 'd1', exercise: { ...ex('b', 'B'), bodyweight: true, restSeconds: 30 } });
  run({ type: 'addExercise', dayId: 'd2', exercise: ex('c', 'C') });
  run({ type: 'moveExercise', dayId: 'd1', exerciseId: 'b', dir: -1 });
  run({ type: 'moveExercise', dayId: 'd1', exerciseId: 'b', dir: -1 });
  run({ type: 'moveDay', dayId: 'd2', dir: -1 });
  run({ type: 'renameDay', dayId: 'd2', name: 'Second' });
  run({ type: 'setSets', weekKey: '2026-W47', dayId: 'd1', exerciseId: 'a', sets: [{ weight: 50, reps: 5 }], at: '2026-11-20T10:00:00.000Z' });
  run({ type: 'setSets', weekKey: '2026-W48', dayId: 'd1', exerciseId: 'b', sets: [{ weight: null, reps: 8 }], at: '2026-11-27T10:00:00.000Z' });
  run({ type: 'setSets', weekKey: '2026-W48', dayId: 'd1', exerciseId: 'a', sets: [{ weight: 52.5, reps: null }], at: '2026-11-27T10:01:00.000Z' });
  run({ type: 'addExtra', weekKey: '2026-W48', dayId: 'd2', exercise: { ...ex('x1', 'X'), replaces: 'c' }, at: '2026-11-27T11:00:00.000Z' });
  run({ type: 'addExtra', weekKey: '2026-W48', dayId: 'd2', exercise: { ...ex('x2', 'Y'), replaces: 'c' }, at: '2026-11-27T11:00:00.000Z' });
  run({ type: 'addExtra', weekKey: '2026-W48', dayId: 'd2', exercise: ex('x3', 'Z'), at: '2026-11-27T11:00:00.000Z' });
  run({ type: 'setSets', weekKey: '2026-W48', dayId: 'd2', exerciseId: 'x3', sets: [{ weight: 10, reps: 10 }], at: '2026-11-27T11:05:00.000Z' });
  run({ type: 'removeExtra', weekKey: '2026-W48', dayId: 'd2', exerciseId: 'x1', at: '2026-11-27T11:06:00.000Z' });
  run({ type: 'setSets', weekKey: '2026-W48', dayId: 'd1', exerciseId: 'a', sets: [{ weight: null, reps: null }], at: '2026-11-27T11:07:00.000Z' });
  run({ type: 'updateExercise', dayId: 'd1', exercise: { ...ex('a', 'A2'), note: 'n' } });
  run({ type: 'setBodyWeight', date: '2026-11-20', kg: 80 });
  run({ type: 'setBodyWeight', date: '2026-11-10', kg: 81 });
  run({ type: 'setBodyWeight', date: '2026-11-20', kg: 79 });
  run({ type: 'deleteBodyWeight', date: '2026-11-10' });
  run({ type: 'setSettings', settings: { unit: 'lb', restSound: false } });
  run({ type: 'deleteExercise', dayId: 'd1', exerciseId: 'b', deleteHistory: false });
  run({ type: 'deleteDay', dayId: 'd1', deleteHistory: false });
  run({ type: 'deleteDay', dayId: 'd2', deleteHistory: true });
  run({ type: 'addDay', id: 'd3', name: 'Three' });
  run({ type: 'addExercise', dayId: 'd3', exercise: ex('e', 'E') });
  run({ type: 'setSets', weekKey: '2026-W48', dayId: 'd3', exerciseId: 'e', sets: [{ weight: 1, reps: 1 }], at: '2026-11-28T10:00:00.000Z' });
  run({ type: 'loadPlan', days: templateDays(FIVE_DAY_SPLIT, (() => { let i = 0; return () => `t${i++}`; })()) });
  run({ type: 'deleteHistory', exerciseIds: ['a', 'e'] });
  for (let i = 0; i < 8; i++) run({ type: 'addDay', id: `m${i}`, name: `M${i}` });
  run({ type: 'reset' });
  return steps;
}

it('writes parity fixtures', () => {
  mkdirSync(OUT, { recursive: true });
  const states = [
    ['kg', build(7, 'kg')],
    ['lb', build(42, 'lb')],
    ['sparse', build(1234, 'kg')],
  ] as const;
  for (const [name, state] of states) {
    writeFileSync(`${OUT}/state-${name}.json`, JSON.stringify({ input: serialize(state), now: NOW, out: outputs(state) }, null, 1));
  }
  writeFileSync(`${OUT}/suggest.json`, JSON.stringify(suggestCases(), null, 1));
  writeFileSync(`${OUT}/format.json`, JSON.stringify(formatCases(), null, 1));
  writeFileSync(`${OUT}/weeks.json`, JSON.stringify(weekCases(), null, 1));
  writeFileSync(`${OUT}/backup.json`, JSON.stringify(backupCases(), null, 1));
  writeFileSync(`${OUT}/reducer.json`, JSON.stringify(reducerCases(), null, 1));
  writeFileSync(`${OUT}/templates.json`, JSON.stringify(templateDays(FIVE_DAY_SPLIT, (() => { let i = 0; return () => `t${i++}`; })()), null, 1));
});
