import { useEffect, useLayoutEffect, useRef } from 'react';
import { NavLink, Outlet, useLocation, useNavigationType } from 'react-router-dom';
import { Icon, type IconName } from './components/Icon';
import { UpdateBanner } from './components/UpdateBanner';
import { useStore } from './lib/store';
import { checkForUpdate } from './lib/update';

const TABS: { to: string; label: string; icon: IconName }[] = [
  { to: '/', label: 'Progress', icon: 'dashboard' },
  { to: '/log', label: 'Log', icon: 'log' },
  { to: '/plan', label: 'Plan', icon: 'plan' },
  { to: '/settings', label: 'Settings', icon: 'settings' },
];

/** How deep a screen sits below its tab: tab roots are 1, their sub-screens 2. */
function depth(pathname: string): number {
  const parts = pathname.split('/').filter(Boolean);
  return parts[0] === 'exercise' || (parts[0] === 'log' && parts.length >= 3) ? 2 : 1;
}

export function App() {
  const { saveFailed } = useStore();
  const { pathname } = useLocation();
  const navigationType = useNavigationType();
  const previous = useRef(pathname);
  const main = useRef<HTMLElement>(null);

  // Tell the stylesheet which way the screen change goes, so the transition
  // can slide in the matching direction. Runs before the transition animates.
  useLayoutEffect(() => {
    const from = previous.current;
    previous.current = pathname;
    if (from === pathname) return;
    const deeper = depth(pathname) - depth(from);
    document.documentElement.dataset.nav = deeper > 0 ? 'forward' : deeper < 0 ? 'back' : 'switch';
  }, [pathname]);

  useEffect(() => {
    // Going back keeps the scroll position the browser restores; a new screen starts at the top.
    if (navigationType !== 'POP') window.scrollTo(0, 0);
    // Let screen-reader and keyboard users start at the new screen's content.
    main.current?.focus({ preventScroll: true });
    const heading = main.current?.querySelector('h1')?.textContent;
    document.title = heading ? `${heading} · FitTrack` : 'FitTrack';
  }, [pathname, navigationType]);

  // Android app only: look for a newer version on start and whenever the app
  // comes back to the foreground. The check throttles itself.
  useEffect(() => {
    const check = () => {
      if (document.visibilityState === 'visible') void checkForUpdate();
    };
    check();
    document.addEventListener('visibilitychange', check);
    return () => document.removeEventListener('visibilitychange', check);
  }, []);

  return (
    <div className="app">
      {saveFailed && (
        <p className="banner" role="alert">
          Your last change could not be saved. The phone's storage may be full or blocked.
        </p>
      )}
      <main className="page" ref={main} tabIndex={-1}>
        <UpdateBanner />
        <Outlet />
      </main>
      <nav className="tabbar" aria-label="Main">
        {TABS.map((tab) => (
          <NavLink key={tab.to} to={tab.to} end={tab.to === '/'} className="tab" viewTransition>
            <span className="tab-icon">
              <Icon name={tab.icon} size={22} />
            </span>
            <span>{tab.label}</span>
          </NavLink>
        ))}
      </nav>
    </div>
  );
}
