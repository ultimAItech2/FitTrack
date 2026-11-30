export interface Exercise {
  id: string;
  name: string;
  targetSets: number;
  /** Free text such as "8" or "8-12". */
  targetReps: string;
  note: string;
  /** Rest between sets in seconds. 0 turns the timer off; missing means the default from the settings. */
  restSeconds?: number;
  /** Done with the body as load (pull-ups, dips): body weight counts on top of any entered weight. */
  bodyweight?: boolean;
}

export interface Day {
  id: string;
  name: string;
  exercises: Exercise[];
}

export interface Plan {
  days: Day[];
}

/** One row in the log. Either field may still be empty while typing. */
export interface SetEntry {
  /** Always stored in kilograms. Empty means bodyweight. */
  weight: number | null;
  reps: number | null;
}

/** An exercise that belongs to one logged day only: added on the spot, or done instead of a planned one. */
export interface SessionExercise extends Exercise {
  /** Id of the planned exercise this one stands in for. */
  replaces?: string;
}

export interface Session {
  weekKey: string;
  dayId: string;
  /** ISO timestamp of the last change. */
  updatedAt: string;
  entries: Record<string, SetEntry[]>;
  /** Exercises that are not in the plan, in the order they were added. */
  extras?: SessionExercise[];
}

/** An exercise that left the plan but still has logged history. */
export interface ArchivedExercise {
  id: string;
  name: string;
  dayName: string;
  bodyweight?: boolean;
}

export interface BodyWeightEntry {
  /** Calendar day as "2026-11-30". One entry per day. */
  date: string;
  kg: number;
}

export type Unit = 'kg' | 'lb';
export type Theme = 'system' | 'light' | 'dark';

export interface Settings {
  unit: Unit;
  theme: Theme;
  /** Default rest between sets in seconds. 0 turns the timer off. */
  restSeconds: number;
  /** Play a short tone when the rest is over. */
  restSound: boolean;
}

export interface AppState {
  version: 1;
  plan: Plan;
  /** Keyed by `${weekKey}|${dayId}`. */
  sessions: Record<string, Session>;
  archived: ArchivedExercise[];
  /** Oldest first. */
  bodyWeights: BodyWeightEntry[];
  settings: Settings;
}

export const MAX_DAYS = 7;
export const MIN_DAYS = 1;
export const MAX_SETS = 12;
/** One-off exercises per logged day. */
export const MAX_EXTRAS = 10;
export const DEFAULT_REST_SECONDS = 90;
export const MAX_REST_SECONDS = 600;

export const sessionKey = (weekKey: string, dayId: string) => `${weekKey}|${dayId}`;

export function emptyState(): AppState {
  return {
    version: 1,
    plan: { days: [] },
    sessions: {},
    archived: [],
    bodyWeights: [],
    settings: { unit: 'kg', theme: 'system', restSeconds: DEFAULT_REST_SECONDS, restSound: true },
  };
}
