export interface Exercise {
  id: string;
  name: string;
  targetSets: number;
  /** Free text such as "8" or "8-12". */
  targetReps: string;
  note: string;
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

export interface Session {
  weekKey: string;
  dayId: string;
  /** ISO timestamp of the last change. */
  updatedAt: string;
  entries: Record<string, SetEntry[]>;
}

/** An exercise that left the plan but still has logged history. */
export interface ArchivedExercise {
  id: string;
  name: string;
  dayName: string;
}

export type Unit = 'kg' | 'lb';
export type Theme = 'system' | 'light' | 'dark';

export interface Settings {
  unit: Unit;
  theme: Theme;
}

export interface AppState {
  version: 1;
  plan: Plan;
  /** Keyed by `${weekKey}|${dayId}`. */
  sessions: Record<string, Session>;
  archived: ArchivedExercise[];
  settings: Settings;
}

export const MAX_DAYS = 7;
export const MIN_DAYS = 1;

export const sessionKey = (weekKey: string, dayId: string) => `${weekKey}|${dayId}`;

export function emptyState(): AppState {
  return {
    version: 1,
    plan: { days: [] },
    sessions: {},
    archived: [],
    settings: { unit: 'kg', theme: 'system' },
  };
}
