import { describe, expect, it } from 'vitest';
import {
  lastWorkout,
  weekOverWeek,
  workoutsInWeek,
  buildInsights,
  buildProgress,
  dayStatus,
  e1rm,
  exerciseTemplates,
  lastPerformance,
  recordEvents,
  recordsOf,
  sessionSlots,
  summarize,
  trendOf,
  weeksSinceBest,
} from './analysis';
import { reducer } from './state';
import { emptyState, type AppState, type SetEntry } from './types';
import { addWeeks } from './weeks';

const NOW = '2026-W48';
const set = (weight: number | null, reps: number | null): SetEntry => ({ weight, reps });

/** Push day with bench and dips, legs day with squat. */
function plan(): AppState {
  let s = emptyState();
  s = reducer(s, { type: 'addDay', id: 'push', name: 'Push' });
  s = reducer(s, { type: 'addDay', id: 'legs', name: 'Legs' });
  const ex = (id: string, name: string) => ({ id, name, targetSets: 3, targetReps: '8', note: '' });
  s = reducer(s, { type: 'addExercise', dayId: 'push', exercise: ex('bench', 'Bench press') });
  s = reducer(s, { type: 'addExercise', dayId: 'push', exercise: ex('dips', 'Dips') });
  s = reducer(s, { type: 'addExercise', dayId: 'legs', exercise: ex('squat', 'Squat') });
  return s;
}

function log(s: AppState, weeksAgo: number, dayId: string, exerciseId: string, sets: SetEntry[]): AppState {
  return reducer(s, {
    type: 'setSets',
    weekKey: addWeeks(NOW, -weeksAgo),
    dayId,
    exerciseId,
    sets,
    at: '2026-11-29T10:00:00.000Z',
  });
}

const find = (s: AppState, key: string) => buildProgress(s).find((p) => p.key === key)!;

describe('e1rm', () => {
  it('uses the Epley formula', () => {
    expect(e1rm(100, 1)).toBe(100);
    expect(e1rm(100, 10)).toBeCloseTo(133.33, 2);
    expect(e1rm(80, 6)).toBeCloseTo(96, 5);
  });
});

describe('buildProgress', () => {
  it('ignores unfinished rows and reads an empty weight as bodyweight', () => {
    let s = plan();
    s = log(s, 0, 'push', 'bench', [set(80, 8), set(80, null), set(null, null)]);
    s = log(s, 0, 'push', 'dips', [set(null, 12), set(null, 10)]);
    const bench = find(s, 'bench press');
    expect(bench.weeks).toHaveLength(1);
    expect(bench.weeks[0].sets).toEqual([{ weight: 80, reps: 8 }]);
    expect(bench.weeks[0].volume).toBe(640);
    expect(bench.bodyweight).toBe(false);
    const dips = find(s, 'dips');
    expect(dips.bodyweight).toBe(true);
    expect(dips.weeks[0].maxReps).toBe(12);
    expect(dips.weeks[0].totalReps).toBe(22);
  });

  it('computes the weekly figures', () => {
    const s = log(plan(), 0, 'push', 'bench', [set(80, 8), set(85, 5), set(85, 6), set(70, 12)]);
    const w = find(s, 'bench press').weeks[0];
    expect(w.topWeight).toBe(85);
    expect(w.topWeightReps).toBe(6);
    expect(w.bestE1rm).toBeCloseTo(85 * 1.2, 5);
    expect(w.bestSet).toEqual({ weight: 85, reps: 6 });
    expect(w.volume).toBe(640 + 425 + 510 + 840);
  });

  it('merges exercises that share a name across days', () => {
    let s = plan();
    s = reducer(s, {
      type: 'addExercise',
      dayId: 'legs',
      exercise: { id: 'bench2', name: '  bench  PRESS ', targetSets: 3, targetReps: '', note: '' },
    });
    s = log(s, 1, 'push', 'bench', [set(80, 8)]);
    s = log(s, 0, 'legs', 'bench2', [set(82.5, 8)]);
    const bench = find(s, 'bench press');
    expect(bench.ids.sort()).toEqual(['bench', 'bench2']);
    expect(bench.weeks.map((w) => w.topWeight)).toEqual([80, 82.5]);
  });

  it('keeps history of a deleted exercise as archived', () => {
    let s = log(plan(), 1, 'legs', 'squat', [set(100, 5)]);
    s = reducer(s, { type: 'deleteExercise', dayId: 'legs', exerciseId: 'squat', deleteHistory: false });
    expect(s.plan.days[1].exercises).toHaveLength(0);
    const squat = find(s, 'squat');
    expect(squat.archived).toBe(true);
    expect(squat.weeks).toHaveLength(1);
  });

  it('erases history when asked to', () => {
    let s = log(plan(), 1, 'legs', 'squat', [set(100, 5)]);
    s = reducer(s, { type: 'deleteExercise', dayId: 'legs', exerciseId: 'squat', deleteHistory: true });
    expect(s.sessions).toEqual({});
    expect(s.archived).toEqual([]);
    expect(buildProgress(s).some((p) => p.key === 'squat')).toBe(false);
  });
});

describe('trend', () => {
  it('compares with the result at least four weeks back', () => {
    let s = plan();
    [100, 100, 102.5, 105, 105, 110].forEach((kg, i) => {
      s = log(s, 5 - i, 'legs', 'squat', [set(kg, 5)]);
    });
    const t = trendOf(find(s, 'squat'));
    expect(t.dir).toBe('up');
    expect(t.span).toBe(4);
    expect(t.pct).toBeCloseTo(10, 5); // 110 against 100 four weeks earlier
  });

  it('falls back to the first result for short histories', () => {
    let s = plan();
    s = log(s, 1, 'legs', 'squat', [set(100, 5)]);
    s = log(s, 0, 'legs', 'squat', [set(95, 5)]);
    const t = trendOf(find(s, 'squat'));
    expect(t.dir).toBe('down');
    expect(t.span).toBe(1);
    expect(t.pct).toBeCloseTo(-5, 5);
  });

  it('is "new" with a single week and "flat" inside the band', () => {
    let s = log(plan(), 1, 'legs', 'squat', [set(100, 5)]);
    expect(trendOf(find(s, 'squat')).dir).toBe('new');
    s = log(s, 0, 'legs', 'squat', [set(100.5, 5)]);
    expect(trendOf(find(s, 'squat')).dir).toBe('flat');
  });

  it('uses reps for bodyweight exercises', () => {
    let s = plan();
    s = log(s, 2, 'push', 'dips', [set(null, 10)]);
    s = log(s, 0, 'push', 'dips', [set(null, 12)]);
    const t = trendOf(find(s, 'dips'));
    expect(t.dir).toBe('up');
    expect(t.pct).toBeCloseTo(20, 5);
  });

  it('counts logged weeks since the best result', () => {
    let s = plan();
    [100, 105, 105, 102.5, 105].forEach((kg, i) => {
      s = log(s, 4 - i, 'legs', 'squat', [set(kg, 5)]);
    });
    expect(weeksSinceBest(find(s, 'squat'))).toBe(3);
  });
});

describe('records', () => {
  it('finds the all-time bests and when they happened', () => {
    let s = plan();
    s = log(s, 3, 'push', 'bench', [set(80, 8), set(80, 7)]);
    s = log(s, 2, 'push', 'bench', [set(85, 5), set(80, 9)]);
    s = log(s, 1, 'push', 'bench', [set(85, 4), set(70, 15)]);
    const r = recordsOf(find(s, 'bench press'));
    expect(r.heaviest).toEqual({ weight: 85, reps: 5, weekKey: addWeeks(NOW, -2) });
    expect(r.bestE1rm?.weight).toBe(70);
    expect(r.bestE1rm?.value).toBeCloseTo(105, 5);
    expect(r.mostReps).toEqual({ weight: 70, reps: 15, weekKey: addWeeks(NOW, -1) });
    expect(r.bestVolume).toEqual({ volume: 85 * 4 + 70 * 15, weekKey: addWeeks(NOW, -1) });
    expect(r.repsByWeight.map((x) => [x.weight, x.reps])).toEqual([
      [85, 5],
      [80, 9],
      [70, 15],
    ]);
  });

  it('reports a record event only when earlier weeks are beaten', () => {
    let s = plan();
    s = log(s, 3, 'push', 'bench', [set(80, 8)]);
    s = log(s, 2, 'push', 'bench', [set(80, 8)]);
    s = log(s, 1, 'push', 'bench', [set(80, 9)]);
    s = log(s, 0, 'push', 'bench', [set(85, 8)]);
    const events = recordEvents(buildProgress(s));
    expect(events.map((e) => [e.weekKey, e.kind])).toEqual([
      [NOW, 'weight'],
      [addWeeks(NOW, -1), 'e1rm'],
    ]);
    expect(events[0].set).toEqual({ weight: 85, reps: 8 });
  });
});

describe('summary', () => {
  it('counts trained days, volume and like-for-like change', () => {
    let s = plan();
    s = log(s, 1, 'push', 'bench', [set(80, 10)]); // 800
    s = log(s, 1, 'legs', 'squat', [set(100, 10)]); // 1000
    s = log(s, 0, 'push', 'bench', [set(88, 10)]); // 880
    const sum = summarize(s, NOW);
    expect(sum.daysPlanned).toBe(2);
    expect(sum.daysDone).toBe(1);
    expect(sum.volumeThisWeek).toBe(880);
    expect(sum.volumeLastWeek).toBe(1800);
    expect(sum.likeForLikePct).toBeCloseTo(10, 5); // push day only: 880 against 800
    expect(sum.totalSessions).toBe(3);
    expect(sum.weeklyVolume).toHaveLength(12);
    expect(sum.weeklyVolume.at(-1)).toMatchObject({ weekKey: NOW, volume: 880, sessions: 1 });
    expect(sum.weeklyVolume.at(-2)).toMatchObject({ volume: 1800, sessions: 2 });
    expect(sum.weeklyVolume[0].volume).toBe(0);
  });

  it('keeps a streak alive while the current week is still empty', () => {
    let s = plan();
    s = log(s, 3, 'legs', 'squat', [set(100, 5)]);
    s = log(s, 2, 'legs', 'squat', [set(100, 5)]);
    s = log(s, 1, 'legs', 'squat', [set(100, 5)]);
    expect(summarize(s, NOW).streak).toBe(3);
    s = log(s, 0, 'legs', 'squat', [set(100, 5)]);
    expect(summarize(s, NOW).streak).toBe(4);
  });

  it('breaks the streak after a missed week', () => {
    let s = plan();
    s = log(s, 3, 'legs', 'squat', [set(100, 5)]);
    s = log(s, 2, 'legs', 'squat', [set(100, 5)]);
    expect(summarize(s, NOW).streak).toBe(0);
    s = log(s, 0, 'legs', 'squat', [set(100, 5)]);
    expect(summarize(s, NOW).streak).toBe(1);
  });

  it('reports day status', () => {
    let s = plan();
    const push = s.plan.days[0];
    expect(dayStatus(s, NOW, push).status).toBe('open');
    s = log(s, 0, 'push', 'bench', [set(80, 8)]);
    expect(dayStatus(s, NOW, push)).toMatchObject({ status: 'partial', done: 1, total: 2, volume: 640 });
    s = log(s, 0, 'push', 'dips', [set(null, 12)]);
    expect(dayStatus(s, NOW, push).status).toBe('done');
  });
});

describe('lastPerformance', () => {
  it('returns the most recent earlier week, skipping empty ones', () => {
    let s = plan();
    s = log(s, 4, 'push', 'bench', [set(77.5, 8)]);
    s = log(s, 2, 'push', 'bench', [set(80, 8), set(80, 7)]);
    s = log(s, 0, 'push', 'bench', [set(82.5, 8)]);
    expect(lastPerformance(s, 'bench', NOW)).toEqual({
      weekKey: addWeeks(NOW, -2),
      sets: [
        { weight: 80, reps: 8 },
        { weight: 80, reps: 7 },
      ],
    });
    expect(lastPerformance(s, 'bench', addWeeks(NOW, -4))).toBeNull();
    expect(lastPerformance(s, 'squat', NOW)).toBeNull();
  });
});

describe('insights', () => {
  const load = (kg: number) => `${kg} kg`;

  it('reports records, trends, stalls and consistency', () => {
    let s = plan();
    [80, 80, 82.5, 82.5, 85].forEach((kg, i) => {
      s = log(s, 4 - i, 'push', 'bench', [set(kg, 8)]);
    });
    [100, 105, 105, 105, 102.5].forEach((kg, i) => {
      s = log(s, 4 - i, 'legs', 'squat', [set(kg, 5)]);
    });
    [12, 12, 11, 11, 10].forEach((reps, i) => {
      s = log(s, 4 - i, 'push', 'dips', [set(null, reps)]);
    });
    const progress = buildProgress(s);
    const texts = buildInsights(progress, summarize(s, NOW), load).map((i) => `${i.kind}: ${i.text}`);
    expect(texts).toEqual([
      'record: New record: Bench press, 85 kg × 8',
      'up: Squat up 2.5% in 4 weeks',
      'down: Dips down 17% in 4 weeks',
      'info: All 2 planned days done this week',
    ]);
  });

  it('flags a stall when nothing has moved', () => {
    let s = plan();
    [100, 100, 100, 100].forEach((kg, i) => {
      s = log(s, 3 - i, 'legs', 'squat', [set(kg, 5)]);
    });
    const texts = buildInsights(buildProgress(s), summarize(s, NOW), load).map((i) => i.text);
    expect(texts).toContain('Squat: no new best in the last 3 logged weeks');
    expect(texts).toContain('4-week streak. 1 day left this week');
  });

  it('says nothing without data', () => {
    const s = plan();
    expect(buildInsights(buildProgress(s), summarize(s, NOW), load)).toEqual([]);
  });
});

describe('body weight as load', () => {
  // 2026-11-23 is the Monday of the current week (W48).
  const weigh = (s: AppState, date: string, kg: number) => reducer(s, { type: 'setBodyWeight', date, kg });

  it('counts body weight × reps for sets without a weight', () => {
    let s = plan();
    s = log(s, 0, 'push', 'bench', [set(100, 5)]);
    s = log(s, 0, 'push', 'dips', [set(null, 10), set(null, 8)]);
    expect(summarize(s, NOW).volumeThisWeek).toBe(500);
    s = weigh(s, '2026-11-23', 80);
    expect(summarize(s, NOW).volumeThisWeek).toBe(500 + 80 * 18);
    expect(dayStatus(s, NOW, s.plan.days[0]).volume).toBe(500 + 80 * 18);
    const dips = find(s, 'dips');
    expect(dips.bodyweight).toBe(true);
    expect(dips.bodyLoad).toBe(true);
    expect(dips.weeks[0].volume).toBe(80 * 18);
    expect(find(s, 'bench press').bodyLoad).toBe(false);
  });

  it('leaves added weight alone unless the exercise is a body weight exercise', () => {
    let s = plan();
    s = log(s, 0, 'push', 'dips', [set(10, 8)]);
    s = weigh(s, '2026-11-23', 80);
    expect(summarize(s, NOW).volumeThisWeek).toBe(80);
    s = reducer(s, {
      type: 'updateExercise',
      dayId: 'push',
      exercise: { id: 'dips', name: 'Dips', targetSets: 3, targetReps: '8', note: '', bodyweight: true },
    });
    expect(summarize(s, NOW).volumeThisWeek).toBe(90 * 8);
    expect(find(s, 'dips').weeks[0].volume).toBe(90 * 8);
    // The strength measure stays the entered weight.
    expect(find(s, 'dips').weeks[0].topWeight).toBe(10);
  });

  it('uses the weight of the time, and the first entry for weeks before it', () => {
    let s = plan();
    s = log(s, 3, 'push', 'dips', [set(null, 10)]);
    s = log(s, 1, 'push', 'dips', [set(null, 10)]);
    s = log(s, 0, 'push', 'dips', [set(null, 10)]);
    s = weigh(s, '2026-11-16', 82); // last week
    s = weigh(s, '2026-11-25', 80); // this week
    expect(find(s, 'dips').weeks.map((w) => w.volume)).toEqual([820, 820, 800]);
  });

  it('keeps the setting when a body weight exercise is archived', () => {
    let s = plan();
    s = reducer(s, {
      type: 'updateExercise',
      dayId: 'push',
      exercise: { id: 'dips', name: 'Dips', targetSets: 3, targetReps: '8', note: '', bodyweight: true },
    });
    s = log(s, 0, 'push', 'dips', [set(10, 8)]);
    s = weigh(s, '2026-11-23', 80);
    s = reducer(s, { type: 'deleteExercise', dayId: 'push', exerciseId: 'dips', deleteHistory: false });
    expect(s.archived).toEqual([{ id: 'dips', name: 'Dips', dayName: 'Push', bodyweight: true }]);
    expect(find(s, 'dips').weeks[0].volume).toBe(90 * 8);
  });
});

describe('one-off exercises', () => {
  const extra = (id: string, name: string, replaces?: string) => ({
    id,
    name,
    targetSets: 3,
    targetReps: '8',
    note: '',
    ...(replaces ? { replaces } : {}),
  });
  const add = (s: AppState, weeksAgo: number, dayId: string, exercise: ReturnType<typeof extra>) =>
    reducer(s, { type: 'addExtra', weekKey: addWeeks(NOW, -weeksAgo), dayId, exercise, at: '2026-11-29T10:00:00.000Z' });

  it('puts a stand-in where the planned exercise was and added ones last', () => {
    let s = plan();
    s = add(s, 0, 'push', extra('x-pull', 'Face pulls'));
    s = add(s, 0, 'push', extra('x-db', 'Dumbbell press', 'bench'));
    const slots = sessionSlots(s.plan.days[0], s.sessions[`${NOW}|push`]);
    expect(slots.map((slot) => [slot.exercise.name, slot.replaces?.name ?? null, slot.extra])).toEqual([
      ['Dumbbell press', 'Bench press', true],
      ['Dips', null, false],
      ['Face pulls', null, true],
    ]);
    expect(sessionSlots(s.plan.days[0], undefined).map((slot) => slot.exercise.id)).toEqual(['bench', 'dips']);
  });

  it('counts a stand-in towards the day, and an added exercise as a start', () => {
    let s = plan();
    s = add(s, 0, 'push', extra('x-db', 'Dumbbell press', 'bench'));
    expect(dayStatus(s, NOW, s.plan.days[0])).toMatchObject({ status: 'open', done: 0, total: 2 });
    s = log(s, 0, 'push', 'x-db', [set(30, 10)]);
    expect(dayStatus(s, NOW, s.plan.days[0])).toMatchObject({ status: 'partial', done: 1, total: 2, volume: 300 });
    s = log(s, 0, 'push', 'dips', [set(null, 10)]);
    expect(dayStatus(s, NOW, s.plan.days[0])).toMatchObject({ status: 'done', done: 2, total: 2 });

    let t = plan();
    t = add(t, 0, 'legs', extra('x-calf', 'Calf raises'));
    t = log(t, 0, 'legs', 'x-calf', [set(60, 12)]);
    expect(dayStatus(t, NOW, t.plan.days[1])).toMatchObject({ status: 'partial', done: 0, total: 1 });
    expect(summarize(t, NOW).daysDone).toBe(1);
  });

  it('shares history with a planned exercise of the same name', () => {
    let s = plan();
    s = log(s, 1, 'legs', 'squat', [set(100, 5)]);
    s = add(s, 0, 'push', extra('x-squat', 'squat'));
    expect(lastPerformance(s, 'x-squat', NOW)).toEqual({ weekKey: addWeeks(NOW, -1), sets: [{ weight: 100, reps: 5 }] });
    s = log(s, 0, 'push', 'x-squat', [set(105, 5)]);
    const squat = find(s, 'squat');
    expect(squat.archived).toBe(false);
    expect(squat.weeks.map((w) => w.topWeight)).toEqual([100, 105]);
  });

  it('gets its own history when it is not in the plan, and remembers it next time', () => {
    let s = plan();
    s = add(s, 1, 'push', extra('x1', 'Face pulls'));
    s = log(s, 1, 'push', 'x1', [set(20, 15)]);
    s = add(s, 0, 'push', extra('x2', 'Face pulls'));
    expect(lastPerformance(s, 'x2', NOW)?.sets).toEqual([{ weight: 20, reps: 15 }]);
    const pulls = find(s, 'face pulls');
    expect(pulls.archived).toBe(true);
    expect(pulls.ids).toEqual(['x1', 'x2']);
    expect(buildProgress(s).map((p) => p.key)).toEqual(['bench press', 'dips', 'squat', 'face pulls']);
  });

  it('offers known names once each, plan first', () => {
    let s = plan();
    s = add(s, 1, 'push', extra('x1', 'Face pulls'));
    s = add(s, 0, 'push', { ...extra('x2', 'face pulls'), targetSets: 4 });
    s = log(s, 0, 'legs', 'squat', [set(100, 5)]);
    s = reducer(s, { type: 'deleteExercise', dayId: 'legs', exerciseId: 'squat', deleteHistory: false });
    expect(exerciseTemplates(s)).toEqual([
      { name: 'Bench press', planned: true, targetSets: 3, targetReps: '8' },
      { name: 'Dips', planned: true, targetSets: 3, targetReps: '8' },
      { name: 'face pulls', planned: false, targetSets: 4, targetReps: '8' },
      { name: 'Squat', planned: false },
    ]);
  });
});


describe('weekOverWeek', () => {
  it('compares the heaviest set with the previous logged week', () => {
    let s = plan();
    s = log(s, 3, 'push', 'bench', [set(80, 8), set(80, 7)]);
    s = log(s, 2, 'push', 'bench', [set(82.5, 6), set(80, 8)]);
    s = log(s, 0, 'push', 'bench', [set(80, 10)]);
    const rows = weekOverWeek(find(s, 'bench press'));
    expect(rows.map((r) => [r.value, r.reps, r.change, r.gap])).toEqual([
      [80, 8, null, null],
      [82.5, 6, 2.5, 1],
      [80, 10, -2.5, 2],
    ]);
    expect(rows[1].changePct).toBeCloseTo(3.125, 5);
    expect(rows[2].changePct).toBeCloseTo(-3.03, 2);
  });

  it('uses the most reps for bodyweight exercises', () => {
    let s = plan();
    s = log(s, 1, 'push', 'dips', [set(null, 10), set(null, 8)]);
    s = log(s, 0, 'push', 'dips', [set(null, 12)]);
    const rows = weekOverWeek(find(s, 'dips'));
    expect(rows.map((r) => [r.value, r.change])).toEqual([
      [10, null],
      [12, 2],
    ]);
    expect(rows[1].changePct).toBeCloseTo(20, 5);
  });

  it('reports no change for an unchanged weight', () => {
    let s = plan();
    s = log(s, 1, 'legs', 'squat', [set(100, 5)]);
    s = log(s, 0, 'legs', 'squat', [set(100, 6)]);
    expect(weekOverWeek(find(s, 'squat'))[1]).toMatchObject({ change: 0, changePct: 0, reps: 6 });
  });
});

describe('workout volume per day', () => {
  const at = (s: AppState, weeksAgo: number, dayId: string, exerciseId: string, sets: SetEntry[], time: string) =>
    reducer(s, { type: 'setSets', weekKey: addWeeks(NOW, -weeksAgo), dayId, exerciseId, sets, at: time });

  it('finds the most recent workout and compares it with the same day before', () => {
    let s = plan();
    s = at(s, 2, 'legs', 'squat', [set(100, 10)], '2026-11-12T10:00:00Z'); // 1000
    s = at(s, 1, 'push', 'bench', [set(80, 10)], '2026-11-20T10:00:00Z'); // 800
    s = at(s, 0, 'legs', 'squat', [set(110, 10)], '2026-11-26T10:00:00Z'); // 1100
    s = at(s, 0, 'push', 'bench', [set(85, 10)], '2026-11-24T10:00:00Z'); // 850
    const last = lastWorkout(s)!;
    expect(last).toMatchObject({ dayId: 'legs', dayName: 'Legs', weekKey: NOW, volume: 1100 });
    expect(last.previous).toEqual({ weekKey: addWeeks(NOW, -2), volume: 1000 });
    expect(last.changePct).toBeCloseTo(10, 5);
  });

  it('does not treat a correction to an older week as the latest workout', () => {
    let s = plan();
    s = at(s, 0, 'push', 'bench', [set(85, 10)], '2026-11-24T10:00:00Z');
    s = at(s, 3, 'legs', 'squat', [set(100, 5)], '2026-11-28T10:00:00Z');
    expect(lastWorkout(s)).toMatchObject({ dayId: 'push', previous: null, changePct: null });
  });

  it('lists the days trained in a week in plan order', () => {
    let s = plan();
    s = at(s, 1, 'push', 'bench', [set(80, 10)], '2026-11-20T10:00:00Z');
    s = at(s, 0, 'legs', 'squat', [set(100, 10)], '2026-11-24T10:00:00Z');
    s = at(s, 0, 'push', 'bench', [set(88, 10)], '2026-11-26T10:00:00Z');
    const days = workoutsInWeek(s, NOW);
    expect(days.map((d) => [d.dayName, d.volume, d.previous?.volume ?? null])).toEqual([
      ['Push', 880, 800],
      ['Legs', 1000, null],
    ]);
    expect(days[0].changePct).toBeCloseTo(10, 5);
    expect(workoutsInWeek(s, addWeeks(NOW, -5))).toEqual([]);
    expect(lastWorkout(plan())).toBeNull();
  });
});
