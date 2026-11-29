import {
  emptyState,
  MAX_DAYS,
  sessionKey,
  type AppState,
  type ArchivedExercise,
  type Day,
  type Exercise,
  type Session,
  type SetEntry,
} from './types';
import { isWeekKey } from './weeks';

export class BackupError extends Error {}

const isObject = (v: unknown): v is Record<string, unknown> =>
  typeof v === 'object' && v !== null && !Array.isArray(v);

const text = (v: unknown, fallback = ''): string => (typeof v === 'string' ? v.slice(0, 200) : fallback);

function numberOrNull(v: unknown): number | null {
  return typeof v === 'number' && Number.isFinite(v) && v >= 0 ? v : null;
}

function readExercise(raw: unknown): Exercise | null {
  if (!isObject(raw) || typeof raw.id !== 'string' || raw.id === '') return null;
  const sets = typeof raw.targetSets === 'number' ? Math.round(raw.targetSets) : 3;
  return {
    id: raw.id,
    name: text(raw.name, 'Exercise'),
    targetSets: Math.min(12, Math.max(1, sets || 3)),
    targetReps: text(raw.targetReps),
    note: text(raw.note),
  };
}

function readDay(raw: unknown): Day | null {
  if (!isObject(raw) || typeof raw.id !== 'string' || raw.id === '') return null;
  const exercises = Array.isArray(raw.exercises)
    ? raw.exercises.map(readExercise).filter((e): e is Exercise => e !== null)
    : [];
  return { id: raw.id, name: text(raw.name, 'Day'), exercises };
}

function readSets(raw: unknown): SetEntry[] {
  if (!Array.isArray(raw)) return [];
  return raw
    .filter(isObject)
    .slice(0, 30)
    .map((s) => ({ weight: numberOrNull(s.weight), reps: numberOrNull(s.reps) }));
}

function readSession(raw: unknown): Session | null {
  if (!isObject(raw) || !isWeekKey(raw.weekKey) || typeof raw.dayId !== 'string') return null;
  const entries: Session['entries'] = {};
  if (isObject(raw.entries)) {
    for (const [exerciseId, sets] of Object.entries(raw.entries)) {
      const parsed = readSets(sets);
      if (parsed.length > 0) entries[exerciseId] = parsed;
    }
  }
  if (Object.keys(entries).length === 0) return null;
  return {
    weekKey: raw.weekKey,
    dayId: raw.dayId,
    updatedAt: text(raw.updatedAt, new Date(0).toISOString()),
    entries,
  };
}

/**
 * Turns unknown data (a backup file or whatever is in storage) into a valid
 * state. Throws a BackupError when it is not FitTrack data at all; individual
 * broken records are dropped rather than failing the whole import.
 */
export function parseState(raw: unknown): AppState {
  if (!isObject(raw) || !isObject(raw.plan) || !Array.isArray(raw.plan.days)) {
    throw new BackupError('This file is not a FitTrack backup.');
  }
  if (typeof raw.version === 'number' && raw.version > 1) {
    throw new BackupError('This backup was made with a newer version of FitTrack.');
  }

  const state = emptyState();
  const seenDays = new Set<string>();
  for (const rawDay of raw.plan.days.slice(0, MAX_DAYS)) {
    const day = readDay(rawDay);
    if (day && !seenDays.has(day.id)) {
      seenDays.add(day.id);
      state.plan.days.push(day);
    }
  }

  const rawSessions = isObject(raw.sessions) ? Object.values(raw.sessions) : [];
  for (const rawSession of rawSessions) {
    const session = readSession(rawSession);
    if (session) state.sessions[sessionKey(session.weekKey, session.dayId)] = session;
  }

  if (Array.isArray(raw.archived)) {
    state.archived = raw.archived
      .filter(isObject)
      .filter((a) => typeof a.id === 'string' && a.id !== '')
      .map((a): ArchivedExercise => ({ id: a.id as string, name: text(a.name, 'Exercise'), dayName: text(a.dayName) }));
  }

  if (isObject(raw.settings)) {
    if (raw.settings.unit === 'kg' || raw.settings.unit === 'lb') state.settings.unit = raw.settings.unit;
    const theme = raw.settings.theme;
    if (theme === 'system' || theme === 'light' || theme === 'dark') state.settings.theme = theme;
  }
  return state;
}

export function parseBackup(json: string): AppState {
  let raw: unknown;
  try {
    raw = JSON.parse(json);
  } catch {
    throw new BackupError('This file could not be read. It is not valid JSON.');
  }
  return parseState(raw);
}

export function serialize(state: AppState): string {
  return JSON.stringify(state, null, 2);
}
