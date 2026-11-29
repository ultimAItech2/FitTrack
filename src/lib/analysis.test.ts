import { describe, expect, it } from 'vitest';
import {
  buildInsights,
  buildProgress,
  dayStatus,
  e1rm,
  lastPerformance,
  recordEvents,
  recordsOf,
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
