import {
  emptyState,
  MAX_DAYS,
  MIN_DAYS,
  sessionKey,
  type AppState,
  type ArchivedExercise,
  type Day,
  type Exercise,
  type Session,
  type SetEntry,
  type Settings,
} from './types';

export type Action =
  | { type: 'addDay'; id: string; name: string }
  | { type: 'renameDay'; dayId: string; name: string }
  | { type: 'moveDay'; dayId: string; dir: -1 | 1 }
  | { type: 'deleteDay'; dayId: string; deleteHistory: boolean }
  | { type: 'addExercise'; dayId: string; exercise: Exercise }
  | { type: 'updateExercise'; dayId: string; exercise: Exercise }
  | { type: 'moveExercise'; dayId: string; exerciseId: string; dir: -1 | 1 }
  | { type: 'deleteExercise'; dayId: string; exerciseId: string; deleteHistory: boolean }
  | { type: 'deleteHistory'; exerciseIds: string[] }
  | { type: 'setSets'; weekKey: string; dayId: string; exerciseId: string; sets: SetEntry[]; at: string }
  | { type: 'setSettings'; settings: Partial<Settings> }
  | { type: 'replace'; state: AppState }
  | { type: 'reset' };

function move<T>(list: T[], index: number, dir: -1 | 1): T[] {
  const target = index + dir;
  if (index < 0 || target < 0 || target >= list.length) return list;
  const copy = list.slice();
  [copy[index], copy[target]] = [copy[target], copy[index]];
  return copy;
}

function mapDay(state: AppState, dayId: string, fn: (day: Day) => Day): AppState {
  return { ...state, plan: { days: state.plan.days.map((d) => (d.id === dayId ? fn(d) : d)) } };
}

const isBlank = (s: SetEntry) => s.weight == null && s.reps == null;

/** Removes logged sets for the given exercises and drops sessions left empty. */
function stripHistory(sessions: AppState['sessions'], ids: Set<string>): AppState['sessions'] {
  const next: AppState['sessions'] = {};
  for (const [key, session] of Object.entries(sessions)) {
    const entries: Session['entries'] = {};
    for (const [exerciseId, sets] of Object.entries(session.entries)) {
      if (!ids.has(exerciseId)) entries[exerciseId] = sets;
    }
    if (Object.keys(entries).length > 0) next[key] = { ...session, entries };
  }
  return next;
}

function hasHistory(sessions: AppState['sessions'], exerciseId: string): boolean {
  return Object.values(sessions).some((s) => exerciseId in s.entries);
}

/** Takes exercises out of the plan's bookkeeping: either archive them or erase their logs. */
function retire(state: AppState, day: Day, exercises: Exercise[], deleteHistory: boolean): AppState {
  const ids = new Set(exercises.map((e) => e.id));
  if (deleteHistory) {
    return { ...state, sessions: stripHistory(state.sessions, ids) };
  }
  const archived: ArchivedExercise[] = exercises
    .filter((e) => hasHistory(state.sessions, e.id))
    .map((e) => ({ id: e.id, name: e.name, dayName: day.name }));
  return { ...state, archived: [...state.archived, ...archived] };
}

export function reducer(state: AppState, action: Action): AppState {
  switch (action.type) {
    case 'addDay': {
      if (state.plan.days.length >= MAX_DAYS) return state;
      const day: Day = { id: action.id, name: action.name, exercises: [] };
      return { ...state, plan: { days: [...state.plan.days, day] } };
    }
    case 'renameDay':
      return mapDay(state, action.dayId, (d) => ({ ...d, name: action.name }));
    case 'moveDay': {
      const index = state.plan.days.findIndex((d) => d.id === action.dayId);
      return { ...state, plan: { days: move(state.plan.days, index, action.dir) } };
    }
    case 'deleteDay': {
      const day = state.plan.days.find((d) => d.id === action.dayId);
      if (!day || state.plan.days.length <= MIN_DAYS) return state;
      const next = retire(state, day, day.exercises, action.deleteHistory);
      return { ...next, plan: { days: state.plan.days.filter((d) => d.id !== day.id) } };
    }
    case 'addExercise':
      return mapDay(state, action.dayId, (d) => ({ ...d, exercises: [...d.exercises, action.exercise] }));
    case 'updateExercise':
      return mapDay(state, action.dayId, (d) => ({
        ...d,
        exercises: d.exercises.map((e) => (e.id === action.exercise.id ? action.exercise : e)),
      }));
    case 'moveExercise':
      return mapDay(state, action.dayId, (d) => ({
        ...d,
        exercises: move(
          d.exercises,
          d.exercises.findIndex((e) => e.id === action.exerciseId),
          action.dir,
        ),
      }));
    case 'deleteExercise': {
      const day = state.plan.days.find((d) => d.id === action.dayId);
      const exercise = day?.exercises.find((e) => e.id === action.exerciseId);
      if (!day || !exercise) return state;
      const next = retire(state, day, [exercise], action.deleteHistory);
      return mapDay(next, day.id, (d) => ({
        ...d,
        exercises: d.exercises.filter((e) => e.id !== exercise.id),
      }));
    }
    case 'deleteHistory': {
      const ids = new Set(action.exerciseIds);
      return {
        ...state,
        sessions: stripHistory(state.sessions, ids),
        archived: state.archived.filter((a) => !ids.has(a.id)),
      };
    }
    case 'setSets': {
      const key = sessionKey(action.weekKey, action.dayId);
      const existing = state.sessions[key];
      const entries = { ...(existing?.entries ?? {}) };
      if (action.sets.every(isBlank)) delete entries[action.exerciseId];
      else entries[action.exerciseId] = action.sets;
      const sessions = { ...state.sessions };
      if (Object.keys(entries).length === 0) delete sessions[key];
      else sessions[key] = { weekKey: action.weekKey, dayId: action.dayId, updatedAt: action.at, entries };
      return { ...state, sessions };
    }
    case 'setSettings':
      return { ...state, settings: { ...state.settings, ...action.settings } };
    case 'replace':
      return action.state;
    case 'reset':
      return { ...emptyState(), settings: state.settings };
  }
}
