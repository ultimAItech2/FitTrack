import { createContext, useContext, useEffect, useMemo, useReducer, useState, type Dispatch, type ReactNode } from 'react';
import { parseState } from './backup';
import { syncSystemBars } from './native';
import { reducer, type Action } from './state';
import { emptyState, type AppState } from './types';
import { weekKeyOf } from './weeks';

const STORAGE_KEY = 'fittrack:v1';
/** Page background per theme, mirrored in index.html and the web manifest. */
const THEME_COLOR = { light: '#f1f5f9', dark: '#1f2937' } as const;

function load(): AppState {
  let raw: string | null = null;
  try {
    raw = localStorage.getItem(STORAGE_KEY);
    if (raw === null) return emptyState();
    return parseState(JSON.parse(raw));
  } catch {
    // Keep whatever was there so it is not overwritten by the next save.
    try {
      if (raw !== null) localStorage.setItem(`${STORAGE_KEY}:unreadable`, raw);
    } catch {
      /* storage unavailable */
    }
    return emptyState();
  }
}

interface Store {
  state: AppState;
  dispatch: Dispatch<Action>;
  /** True when the last write to storage failed. */
  saveFailed: boolean;
}

const StoreContext = createContext<Store | null>(null);

export function StoreProvider({ children }: { children: ReactNode }) {
  const [state, dispatch] = useReducer(reducer, undefined, load);
  const [saveFailed, setSaveFailed] = useState(false);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
      setSaveFailed(false);
    } catch {
      setSaveFailed(true);
    }
  }, [state]);

  useEffect(() => {
    const root = document.documentElement;
    if (state.settings.theme === 'system') delete root.dataset.theme;
    else root.dataset.theme = state.settings.theme;
    // The two theme-color tags follow the system setting through their media
    // attribute; a forced theme has to override both.
    const forced = state.settings.theme === 'system' ? null : state.settings.theme;
    document.querySelectorAll<HTMLMetaElement>('meta[name="theme-color"]').forEach((meta) => {
      const own = meta.media.includes('dark') ? 'dark' : 'light';
      meta.content = THEME_COLOR[forced ?? own];
    });
    syncSystemBars(state.settings.theme);
  }, [state.settings.theme]);

  useEffect(() => {
    // Ask the browser not to evict the data under storage pressure.
    void navigator.storage?.persist?.().catch(() => false);
  }, []);

  const value = useMemo(() => ({ state, dispatch, saveFailed }), [state, saveFailed]);
  return <StoreContext.Provider value={value}>{children}</StoreContext.Provider>;
}

export function useStore(): Store {
  const store = useContext(StoreContext);
  if (!store) throw new Error('useStore must be used inside StoreProvider');
  return store;
}

/** The current ISO week, refreshed when the app comes back to the foreground. */
export function useCurrentWeek(): string {
  const [week, setWeek] = useState(() => weekKeyOf(new Date()));
  useEffect(() => {
    const refresh = () => setWeek(weekKeyOf(new Date()));
    document.addEventListener('visibilitychange', refresh);
    window.addEventListener('focus', refresh);
    return () => {
      document.removeEventListener('visibilitychange', refresh);
      window.removeEventListener('focus', refresh);
    };
  }, []);
  return week;
}
