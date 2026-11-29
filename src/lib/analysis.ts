import { sessionKey, type AppState, type Day, type Session, type SetEntry } from './types';
import { weekIndex, weekKeyFromIndex } from './weeks';

export interface CompleteSet {
  /** Kilograms. 0 means bodyweight. */
  weight: number;
  reps: number;
}

/** A set counts once it has reps. An empty weight is read as bodyweight. */
export function completeSets(sets: SetEntry[] | undefined): CompleteSet[] {
  const out: CompleteSet[] = [];
  for (const s of sets ?? []) {
    if (s.reps != null && s.reps > 0) out.push({ weight: s.weight ?? 0, reps: s.reps });
  }
  return out;
}

/** Estimated one-rep max, Epley formula. A single rep is taken as lifted. */
export function e1rm(weight: number, reps: number): number {
  return reps <= 1 ? weight : weight * (1 + reps / 30);
}

/** Exercises with the same name share one progress history, whatever day they are on. */
export function nameKey(name: string): string {
  return name.trim().toLowerCase().replace(/\s+/g, ' ');
}

export interface WeekStat {
  weekKey: string;
  index: number;
  sets: CompleteSet[];
  bestE1rm: number;
  /** The set behind bestE1rm. */
  bestSet: CompleteSet;
  topWeight: number;
  /** Most reps done at topWeight. */
  topWeightReps: number;
  maxReps: number;
  volume: number;
  totalReps: number;
}

export function weekStat(weekKey: string, sets: CompleteSet[]): WeekStat {
  let bestSet = sets[0];
  let bestE1rm = -1;
  let topWeight = -1;
  let topWeightReps = 0;
  let maxReps = 0;
  let volume = 0;
  let totalReps = 0;
  for (const s of sets) {
    const est = e1rm(s.weight, s.reps);
    if (est > bestE1rm || (est === bestE1rm && s.reps > bestSet.reps)) {
      bestE1rm = est;
      bestSet = s;
    }
    if (s.weight > topWeight) {
      topWeight = s.weight;
      topWeightReps = s.reps;
    } else if (s.weight === topWeight && s.reps > topWeightReps) {
      topWeightReps = s.reps;
    }
    if (s.reps > maxReps) maxReps = s.reps;
    volume += s.weight * s.reps;
    totalReps += s.reps;
  }
  return {
    weekKey,
    index: weekIndex(weekKey),
    sets,
    bestE1rm,
    bestSet,
    topWeight,
    topWeightReps,
    maxReps,
    volume,
    totalReps,
  };
}

export interface ExerciseProgress {
  key: string;
  name: string;
  ids: string[];
  /** No longer in the plan. */
  archived: boolean;
  /** Every logged set was without added weight, so reps are the measure. */
  bodyweight: boolean;
  /** Weeks with at least one logged set, oldest first. */
  weeks: WeekStat[];
}

/** The number that stands for "how strong" in a given week. */
export function metric(p: ExerciseProgress, w: WeekStat): number {
  return p.bodyweight ? w.maxReps : w.bestE1rm;
}

interface Group {
  key: string;
  name: string;
  ids: Set<string>;
  archived: boolean;
  byWeek: Map<string, CompleteSet[]>;
}

/** One progress history per exercise name, plan order first, then archived ones. */
export function buildProgress(state: AppState): ExerciseProgress[] {
  const groups = new Map<string, Group>();
  const byId = new Map<string, Group>();

  const add = (id: string, name: string, archived: boolean) => {
    const key = nameKey(name);
    let group = groups.get(key);
    if (!group) {
      group = { key, name, ids: new Set(), archived, byWeek: new Map() };
      groups.set(key, group);
    }
    if (!archived && group.archived) {
      group.archived = false;
      group.name = name;
    }
    group.ids.add(id);
    byId.set(id, group);
  };

  for (const day of state.plan.days) for (const e of day.exercises) add(e.id, e.name, false);
  for (const a of state.archived) add(a.id, a.name, true);

  for (const session of Object.values(state.sessions)) {
    for (const [exerciseId, sets] of Object.entries(session.entries)) {
      const group = byId.get(exerciseId);
      const done = completeSets(sets);
      if (!group || done.length === 0) continue;
      const list = group.byWeek.get(session.weekKey);
      if (list) list.push(...done);
      else group.byWeek.set(session.weekKey, done);
    }
  }

  const all = [...groups.values()].map((g): ExerciseProgress => {
    const weeks = [...g.byWeek.entries()]
      .map(([weekKey, sets]) => weekStat(weekKey, sets))
      .sort((a, b) => a.index - b.index);
    return {
      key: g.key,
      name: g.name,
      ids: [...g.ids],
      archived: g.archived,
      bodyweight: weeks.length > 0 && weeks.every((w) => w.topWeight === 0),
      weeks,
    };
  });
  return [...all.filter((p) => !p.archived), ...all.filter((p) => p.archived)];
}

export type TrendDir = 'up' | 'flat' | 'down' | 'new';

export interface Trend {
  dir: TrendDir;
  /** Signed percentage change. */
  pct: number;
  /** Weeks between the two compared results. */
  span: number;
}

const FLAT_BAND_PCT = 1;
const TREND_WEEKS = 4;

/** Latest result against the most recent one at least four weeks older (or the first one). */
export function trendOf(p: ExerciseProgress): Trend {
  const ws = p.weeks;
  if (ws.length < 2) return { dir: 'new', pct: 0, span: 0 };
  const last = ws[ws.length - 1];
  let base = ws[0];
  for (let i = ws.length - 2; i >= 0; i--) {
    if (last.index - ws[i].index >= TREND_WEEKS) {
      base = ws[i];
      break;
    }
  }
  const from = metric(p, base);
  const to = metric(p, last);
  const span = last.index - base.index;
  if (from <= 0) return { dir: to > 0 ? 'up' : 'flat', pct: 0, span };
  const pct = ((to - from) / from) * 100;
  const dir: TrendDir = pct > FLAT_BAND_PCT ? 'up' : pct < -FLAT_BAND_PCT ? 'down' : 'flat';
  return { dir, pct, span };
}

/** How many logged weeks have passed since the best result was first reached. */
export function weeksSinceBest(p: ExerciseProgress): number {
  let best = -Infinity;
  let bestAt = 0;
  p.weeks.forEach((w, i) => {
    const m = metric(p, w);
    if (m > best) {
      best = m;
      bestAt = i;
    }
  });
  return p.weeks.length === 0 ? 0 : p.weeks.length - 1 - bestAt;
}

export interface Records {
  heaviest: { weight: number; reps: number; weekKey: string } | null;
  bestE1rm: { value: number; weight: number; reps: number; weekKey: string } | null;
  mostReps: { reps: number; weight: number; weekKey: string } | null;
  bestVolume: { volume: number; weekKey: string } | null;
  /** Best reps at each of the five heaviest weights used. */
  repsByWeight: { weight: number; reps: number; weekKey: string }[];
}

export function recordsOf(p: ExerciseProgress): Records {
  const r: Records = { heaviest: null, bestE1rm: null, mostReps: null, bestVolume: null, repsByWeight: [] };
  const byWeight = new Map<number, { weight: number; reps: number; weekKey: string }>();
  for (const w of p.weeks) {
    for (const s of w.sets) {
      const here = { weight: s.weight, reps: s.reps, weekKey: w.weekKey };
      if (!r.heaviest || s.weight > r.heaviest.weight || (s.weight === r.heaviest.weight && s.reps > r.heaviest.reps)) {
        r.heaviest = here;
      }
      const est = e1rm(s.weight, s.reps);
      if (!r.bestE1rm || est > r.bestE1rm.value) r.bestE1rm = { value: est, ...here };
      if (!r.mostReps || s.reps > r.mostReps.reps) r.mostReps = here;
      const known = byWeight.get(s.weight);
      if (!known || s.reps > known.reps) byWeight.set(s.weight, here);
    }
    if (!r.bestVolume || w.volume > r.bestVolume.volume) r.bestVolume = { volume: w.volume, weekKey: w.weekKey };
  }
  if (p.bodyweight) {
    r.heaviest = null;
    r.bestE1rm = null;
    r.bestVolume = null;
  } else {
    r.repsByWeight = [...byWeight.values()].sort((a, b) => b.weight - a.weight).slice(0, 5);
  }
  return r;
}

export interface RecordEvent {
  key: string;
  name: string;
  weekKey: string;
  index: number;
  /** weight: heaviest load so far. e1rm: best estimated max. reps: most reps (bodyweight). */
  kind: 'weight' | 'e1rm' | 'reps';
  set: CompleteSet;
  value: number;
}

/** Every week in which an exercise beat all its earlier weeks. The first week never counts. */
export function recordEvents(progress: ExerciseProgress[]): RecordEvent[] {
  const events: RecordEvent[] = [];
  for (const p of progress) {
    let bestMetric = -Infinity;
    let bestWeight = -Infinity;
    p.weeks.forEach((w, i) => {
      const m = metric(p, w);
      if (i > 0 && m > bestMetric) {
        const base = { key: p.key, name: p.name, weekKey: w.weekKey, index: w.index };
        if (p.bodyweight) {
          events.push({ ...base, kind: 'reps', set: { weight: 0, reps: w.maxReps }, value: w.maxReps });
        } else if (w.topWeight > bestWeight) {
          events.push({
            ...base,
            kind: 'weight',
            set: { weight: w.topWeight, reps: w.topWeightReps },
            value: w.topWeight,
          });
        } else {
          events.push({ ...base, kind: 'e1rm', set: w.bestSet, value: w.bestE1rm });
        }
      }
      bestMetric = Math.max(bestMetric, m);
      bestWeight = Math.max(bestWeight, w.topWeight);
    });
  }
  return events.sort((a, b) => b.index - a.index);
}

export function sessionVolume(session: Session): number {
  let total = 0;
  for (const sets of Object.values(session.entries)) {
    for (const s of completeSets(sets)) total += s.weight * s.reps;
  }
  return total;
}

export function sessionTrained(session: Session | undefined): boolean {
  if (!session) return false;
  return Object.values(session.entries).some((sets) => completeSets(sets).length > 0);
}

export interface DayStatus {
  status: 'open' | 'partial' | 'done';
  /** Exercises of the day with at least one logged set. */
  done: number;
  total: number;
  volume: number;
}

export function dayStatus(state: AppState, weekKey: string, day: Day): DayStatus {
  const session = state.sessions[sessionKey(weekKey, day.id)];
  const done = day.exercises.filter((e) => completeSets(session?.entries[e.id]).length > 0).length;
  const total = day.exercises.length;
  const status = done === 0 ? 'open' : done >= total ? 'done' : 'partial';
  return { status, done, total, volume: session ? sessionVolume(session) : 0 };
}

export interface WeekVolume {
  weekKey: string;
  index: number;
  volume: number;
  sessions: number;
}

export interface Summary {
  currentWeek: string;
  daysPlanned: number;
  /** Planned days with at least one logged set this week. */
  daysDone: number;
  volumeThisWeek: number;
  volumeLastWeek: number;
  /** This week's volume against last week's, counting only the days already trained this week. */
  likeForLikePct: number | null;
  /** Consecutive weeks with at least one workout. An empty current week does not break it. */
  streak: number;
  totalSessions: number;
  /** The last twelve weeks, oldest first, empty weeks included. */
  weeklyVolume: WeekVolume[];
}

const CHART_WEEKS = 12;

export function summarize(state: AppState, currentWeek: string): Summary {
  const current = weekIndex(currentWeek);
  const byIndex = new Map<number, { volume: number; sessions: number }>();
  let totalSessions = 0;
  for (const session of Object.values(state.sessions)) {
    if (!sessionTrained(session)) continue;
    totalSessions++;
    const index = weekIndex(session.weekKey);
    const bucket = byIndex.get(index) ?? { volume: 0, sessions: 0 };
    bucket.volume += sessionVolume(session);
    bucket.sessions++;
    byIndex.set(index, bucket);
  }

  let daysDone = 0;
  let sameDaysNow = 0;
  let sameDaysBefore = 0;
  const lastWeek = weekKeyFromIndex(current - 1);
  for (const day of state.plan.days) {
    const now = state.sessions[sessionKey(currentWeek, day.id)];
    if (!sessionTrained(now)) continue;
    daysDone++;
    const before = state.sessions[sessionKey(lastWeek, day.id)];
    if (before && sessionTrained(before)) {
      sameDaysNow += sessionVolume(now);
      sameDaysBefore += sessionVolume(before);
    }
  }

  let streak = 0;
  let cursor = byIndex.has(current) ? current : current - 1;
  while (byIndex.has(cursor)) {
    streak++;
    cursor--;
  }

  const weeklyVolume: WeekVolume[] = [];
  for (let i = current - CHART_WEEKS + 1; i <= current; i++) {
    const bucket = byIndex.get(i);
    weeklyVolume.push({
      weekKey: weekKeyFromIndex(i),
      index: i,
      volume: bucket?.volume ?? 0,
      sessions: bucket?.sessions ?? 0,
    });
  }

  return {
    currentWeek,
    daysPlanned: state.plan.days.length,
    daysDone,
    volumeThisWeek: byIndex.get(current)?.volume ?? 0,
    volumeLastWeek: byIndex.get(current - 1)?.volume ?? 0,
    likeForLikePct: sameDaysBefore > 0 ? ((sameDaysNow - sameDaysBefore) / sameDaysBefore) * 100 : null,
    streak,
    totalSessions,
    weeklyVolume,
  };
}

export interface LastPerformance {
  weekKey: string;
  sets: CompleteSet[];
}

/** The most recent earlier week in which this exercise (or one with the same name) was logged. */
export function lastPerformance(state: AppState, exerciseId: string, beforeWeek: string): LastPerformance | null {
  let name: string | undefined;
  for (const day of state.plan.days) {
    for (const e of day.exercises) if (e.id === exerciseId) name = e.name;
  }
  if (name === undefined) return null;
  const key = nameKey(name);
  const ids = new Set<string>([exerciseId]);
  for (const day of state.plan.days) {
    for (const e of day.exercises) if (nameKey(e.name) === key) ids.add(e.id);
  }
  for (const a of state.archived) if (nameKey(a.name) === key) ids.add(a.id);

  const before = weekIndex(beforeWeek);
  let best: { index: number; own: boolean; weekKey: string; sets: CompleteSet[] } | null = null;
  for (const session of Object.values(state.sessions)) {
    const index = weekIndex(session.weekKey);
    if (index >= before) continue;
    for (const id of ids) {
      const sets = completeSets(session.entries[id]);
      if (sets.length === 0) continue;
      const own = id === exerciseId;
      if (!best || index > best.index || (index === best.index && own && !best.own)) {
        best = { index, own, weekKey: session.weekKey, sets };
      }
    }
  }
  return best ? { weekKey: best.weekKey, sets: best.sets } : null;
}

export type InsightKind = 'record' | 'up' | 'stall' | 'down' | 'info';

export interface Insight {
  kind: InsightKind;
  text: string;
  /** Exercise to open when tapped. */
  exerciseKey?: string;
}

const STALL_WEEKS = 3;
const RECENT_WEEKS = 3;
const MAX_RECORD_INSIGHTS = 2;

const plural = (n: number, word: string) => `${n} ${word}${n === 1 ? '' : 's'}`;
const pctText = (pct: number) => {
  const abs = Math.abs(pct);
  return `${abs >= 10 ? Math.round(abs) : Math.round(abs * 10) / 10}%`;
};

/** Short plain-language findings, most noteworthy first. `load` formats kilograms for display. */
export function buildInsights(
  progress: ExerciseProgress[],
  summary: Summary,
  load: (kg: number) => string,
): Insight[] {
  const current = weekIndex(summary.currentWeek);
  const out: Insight[] = [];
  const used = new Set<string>();

  for (const ev of recordEvents(progress)) {
    if (ev.index < current - 1 || used.has(ev.key)) continue;
    if (used.size >= MAX_RECORD_INSIGHTS) break;
    used.add(ev.key);
    const text =
      ev.kind === 'reps'
        ? `New record: ${ev.name}, ${plural(ev.set.reps, 'rep')}`
        : ev.kind === 'weight'
          ? `New record: ${ev.name}, ${load(ev.set.weight)} × ${ev.set.reps}`
          : `New best: ${ev.name}, ${load(ev.set.weight)} × ${ev.set.reps} (est. max ${load(ev.value)})`;
    out.push({ kind: 'record', text, exerciseKey: ev.key });
  }

  const recent = progress.filter(
    (p) => !p.archived && p.weeks.length >= 2 && p.weeks[p.weeks.length - 1].index >= current - RECENT_WEEKS,
  );
  const trends = recent.map((p) => ({ p, trend: trendOf(p) }));

  const ups = trends
    .filter((t) => t.trend.dir === 'up' && !used.has(t.p.key))
    .sort((a, b) => b.trend.pct - a.trend.pct)
    .slice(0, 2);
  for (const { p, trend } of ups) {
    used.add(p.key);
    out.push({
      kind: 'up',
      text: `${p.name} up ${pctText(trend.pct)} in ${plural(trend.span, 'week')}`,
      exerciseKey: p.key,
    });
  }

  const downs = trends
    .filter((t) => t.trend.dir === 'down' && !used.has(t.p.key))
    .sort((a, b) => a.trend.pct - b.trend.pct)
    .slice(0, 1);
  for (const { p, trend } of downs) {
    used.add(p.key);
    out.push({
      kind: 'down',
      text: `${p.name} down ${pctText(trend.pct)} in ${plural(trend.span, 'week')}`,
      exerciseKey: p.key,
    });
  }

  const stalls = trends
    .map((t) => ({ p: t.p, weeks: weeksSinceBest(t.p) }))
    .filter((s) => s.weeks >= STALL_WEEKS && !used.has(s.p.key))
    .sort((a, b) => b.weeks - a.weeks)
    .slice(0, 1);
  for (const { p, weeks } of stalls) {
    used.add(p.key);
    out.push({
      kind: 'stall',
      text: `${p.name}: no new best in the last ${weeks} logged weeks`,
      exerciseKey: p.key,
    });
  }

  if (summary.daysPlanned > 0 && summary.totalSessions > 0) {
    const left = summary.daysPlanned - summary.daysDone;
    if (left === 0) {
      out.push({ kind: 'info', text: `All ${plural(summary.daysPlanned, 'planned day')} done this week` });
    } else if (summary.streak >= 2) {
      out.push({
        kind: 'info',
        text: `${summary.streak}-week streak. ${plural(left, 'day')} left this week`,
      });
    } else if (summary.streak === 0) {
      out.push({ kind: 'info', text: 'No workout logged this week or last week' });
    }
  }

  return out;
}
