import { useEffect } from 'react';
import { Navigate, NavLink, Route, Routes, useLocation } from 'react-router-dom';
import { Icon, type IconName } from './components/Icon';
import { useStore } from './lib/store';
import { Dashboard } from './pages/Dashboard';
import { ExerciseDetail } from './pages/ExerciseDetail';
import { Log } from './pages/Log';
import { LogDay } from './pages/LogDay';
import { PlanPage } from './pages/Plan';
import { SettingsPage } from './pages/Settings';

const TABS: { to: string; label: string; icon: IconName }[] = [
  { to: '/', label: 'Progress', icon: 'dashboard' },
  { to: '/log', label: 'Log', icon: 'log' },
  { to: '/plan', label: 'Plan', icon: 'plan' },
  { to: '/settings', label: 'Settings', icon: 'settings' },
];

export function App() {
  const { saveFailed } = useStore();
  const { pathname } = useLocation();

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);

  return (
    <div className="app">
      {saveFailed && (
        <p className="banner" role="alert">
          Your last change could not be saved. The phone's storage may be full or blocked.
        </p>
      )}
      <main className="page">
        <Routes>
          <Route path="/" element={<Dashboard />} />
          <Route path="/exercise/:key" element={<ExerciseDetail />} />
          <Route path="/log" element={<Log />} />
          <Route path="/log/:weekKey" element={<Log />} />
          <Route path="/log/:weekKey/:dayId" element={<LogDay />} />
          <Route path="/plan" element={<PlanPage />} />
          <Route path="/settings" element={<SettingsPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <nav className="tabbar" aria-label="Main">
        {TABS.map((tab) => (
          <NavLink key={tab.to} to={tab.to} end={tab.to === '/'} className="tab">
            <Icon name={tab.icon} size={22} />
            <span>{tab.label}</span>
          </NavLink>
        ))}
      </nav>
    </div>
  );
}
