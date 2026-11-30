import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { createHashRouter, Navigate, RouterProvider } from 'react-router-dom';
import { App } from './App';
import { initNative } from './lib/native';
import { RestTimerProvider } from './lib/rest';
import { StoreProvider } from './lib/store';
import { BodyWeightPage } from './pages/BodyWeight';
import { Dashboard } from './pages/Dashboard';
import { ExerciseDetail } from './pages/ExerciseDetail';
import { Log } from './pages/Log';
import { LogDay } from './pages/LogDay';
import { PlanPage } from './pages/Plan';
import { SettingsPage } from './pages/Settings';
import './styles.css';

void initNative();

// A screen transition is skipped by the browser when the viewport changes while
// it runs (rotation, on-screen keyboard). The screen itself still updates, so
// the rejected animation promise is not an error worth reporting.
window.addEventListener('unhandledrejection', (event) => {
  const reason: unknown = event.reason;
  if (reason instanceof DOMException && /transition was (aborted|skipped)/i.test(reason.message)) {
    event.preventDefault();
  }
});

// A hash router keeps deep links working on static hosting and inside the
// Android wrapper. The data router is what enables view transitions.
const router = createHashRouter([
  {
    element: <App />,
    children: [
      { path: '/', element: <Dashboard /> },
      { path: '/exercise/:key', element: <ExerciseDetail /> },
      { path: '/body', element: <BodyWeightPage /> },
      { path: '/log', element: <Log /> },
      { path: '/log/:weekKey', element: <Log /> },
      { path: '/log/:weekKey/:dayId', element: <LogDay /> },
      { path: '/plan', element: <PlanPage /> },
      { path: '/settings', element: <SettingsPage /> },
      { path: '*', element: <Navigate to="/" replace /> },
    ],
  },
]);

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <StoreProvider>
      <RestTimerProvider>
        <RouterProvider router={router} />
      </RestTimerProvider>
    </StoreProvider>
  </StrictMode>,
);
