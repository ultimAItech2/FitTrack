import {
  emptyState,
  MAX_DAYS,
  MAX_EXTRAS,
  MIN_DAYS,
  sessionKey,
  type AppState,
  type ArchivedExercise,
  type Day,
  type Exercise,
  type Session,
  type SessionExercise,
  type SetEntry,
  type Settings,
} from './types';

export type Action =
  | { type: 'addDay'; id: string; name: string }
  | { type: 'renameDay'; dayId: string; name: string }
  | { type: 'moveDay'; dayId: string; dir: -1 | 1 }
  | { type: 'deleteDay'; dayId: string; deleteHistory: boolean }
  | { type: 'loadPlan'; days: Day[] }
  | { type: 'addExercise'; dayId: string; exercise: Exercise }
  | { type: 'updateExercise'; dayId: string; exercise: Exercise }
  | { type: 'moveExercise'; dayId: string; exerciseId: string; dir: -1 | 1 }
  | { type: 'deleteExercise'; dayId: string; exerciseId: string; deleteHistory: boolean }
  | { type: 'deleteHistory'; exerciseIds: string[] }
  | { type: 'setSets'; weekKey: string; dayId: string; exerciseId: string; sets: SetEntry[]; at: string }
  | { type: 'addExtra'; weekKey: string; dayId: string; exercise: SessionExercise; at: string }
  | { type: 'removeExtra'; weekKey: string; dayId: string; exerciseId: string; at: string }
  | { type: 'setBodyWeight'; date: string; kg: number }
  | { type: 'deleteBodyWeight'; date: string }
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

/** A session is worth keeping while it holds logged sets or one-off exercises. */
function withSession(sessions: AppState['sessions'], session: Session): AppState['sessions'] {
  const next = { ...sessions };
  const key = sessionKey(session.weekKey, session.dayId);
  const extras = session.extras ?? [];
  if (Object.keys(session.entries).length === 0 && extras.length === 0) {
    delete next[key];
    return next;
  }
  const { extras: _dropped, ...rest } = session;
  next[key] = extras.length > 0 ? { ...rest, extras } : rest;
  return next;
}

/** Removes logged sets and one-off exercises for the given ids and drops sessions left empty. */
function stripHistory(sessions: AppState['sessions'], ids: Set<string>): AppState['sessions'] {
  let next: AppState['sessions'] = {};
  for (const session of Object.values(sessions)) {
    const entries: Session['entries'] = {};
    for (const [exerciseId, sets] of Object.entries(session.entries)) {
      if (!ids.has(exerciseId)) entries[exerciseId] = sets;
    }
    const extras = session.extras?.filter((e) => !ids.has(e.id));
    next = withSession(next, { ...session, entries, extras });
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
    .map((e) => ({ id: e.id, name: e.name, dayName: day.name, ...(e.bodyweight ? { bodyweight: true } : {}) }));
  return { ...state, archived: [...state.archived, ...archived] };
}

/** The stored session for a week and day, or an empty one to build on. */
function sessionOf(state: AppState, at: { weekKey: string; dayId: string }): Session {
  return (
    state.sessions[sessionKey(at.weekKey, at.dayId)] ?? {
      weekKey: at.weekKey,
      dayId: at.dayId,
      updatedAt: new Date(0).toISOString(),
      entries: {},
    }
  );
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
    case 'loadPlan': {
      if (action.days.length < MIN_DAYS || action.days.length > MAX_DAYS) return state;
      // Old exercises with logs are archived, so their history stays on the Progress page.
      const next = state.plan.days.reduce((acc, day) => retire(acc, day, day.exercises, false), state);
      return { ...next, plan: { days: action.days } };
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
      const existing = sessionOf(state, action);
      const entries = { ...existing.entries };
      if (action.sets.every(isBlank)) delete entries[action.exerciseId];
      else entries[action.exerciseId] = action.sets;
      return { ...state, sessions: withSession(state.sessions, { ...existing, updatedAt: action.at, entries }) };
    }
    case 'addExtra': {
      const existing = sessionOf(state, action);
      const extras = existing.extras ?? [];
      const { exercise } = action;
      const taken = extras.some((e) => e.id === exercise.id || (exercise.replaces && e.replaces === exercise.replaces));
      if (taken || extras.length >= MAX_EXTRAS) return state;
      const session = { ...existing, updatedAt: action.at, extras: [...extras, exercise] };
      return { ...state, sessions: withSession(state.sessions, session) };
    }
    case 'removeExtra': {
      const existing = sessionOf(state, action);
      const entries = { ...existing.entries };
      delete entries[action.exerciseId];
      const extras = existing.extras?.filter((e) => e.id !== action.exerciseId);
      const session = { ...existing, updatedAt: action.at, entries, extras };
      return { ...state, sessions: withSession(state.sessions, session) };
    }
    case 'setBodyWeight': {
      const others = state.bodyWeights.filter((b) => b.date !== action.date);
      const bodyWeights = [...others, { date: action.date, kg: action.kg }].sort((a, b) => a.date.localeCompare(b.date));
      return { ...state, bodyWeights };
    }
    case 'deleteBodyWeight':
      return { ...state, bodyWeights: state.bodyWeights.filter((b) => b.date !== action.date) };
    case 'setSettings':
      return { ...state, settings: { ...state.settings, ...action.settings } };
    case 'replace':
      return action.state;
    case 'reset':
      return { ...emptyState(), settings: state.settings };
  }
}
