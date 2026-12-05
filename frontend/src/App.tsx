import { useCallback, useEffect, useState } from 'react';
import { api, setUnauthorizedHandler } from './api';
import type { CurrentUser, Mortgage } from './types';
import { PermissionsProvider } from './permissions';
import Login from './pages/Login';
import Dashboard from './pages/Dashboard';
import Entries from './pages/Entries';
import Settings from './pages/Settings';

type Page = 'dashboard' | 'entries' | 'settings';
type AuthState = 'checking' | 'out' | 'in';

const PAGES: { id: Page; label: string }[] = [
  { id: 'dashboard', label: 'Dashboard' },
  { id: 'entries', label: 'Payments' },
  { id: 'settings', label: 'Mortgage & rates' },
];

export default function App() {
  const [auth, setAuth] = useState<AuthState>('checking');
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [page, setPage] = useState<Page>('dashboard');
  const [mortgage, setMortgage] = useState<Mortgage | null | undefined>(undefined);

  const loadUser = useCallback(async () => {
    const u = await api.me();
    setUser(u);
    setAuth('in');
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => setAuth('out'));
    if (!api.hasToken()) {
      setAuth('out');
      return;
    }
    loadUser().catch(() => setAuth('out'));
  }, [loadUser]);

  const loadMortgage = useCallback(async () => {
    const m = await api.mortgage();
    setMortgage(m);
    if (!m) setPage('settings');
  }, []);

  useEffect(() => {
    if (auth === 'in') loadMortgage().catch(() => setMortgage(null));
  }, [auth, loadMortgage]);

  if (auth === 'checking' || (auth === 'in' && !user)) return <div className="center muted">Loading…</div>;
  if (auth === 'out') {
    return (
      <Login onLogin={loadUser} />
    );
  }

  const logout = () => {
    api.logout();
    setUser(null);
    setMortgage(undefined);
    setAuth('out');
  };

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">Mortgage Tracker</div>
        <nav className="tabs" aria-label="Sections">
          {PAGES.map((p) => (
            <button
              key={p.id}
              className={`tab ${page === p.id ? 'active' : ''}`}
              onClick={() => setPage(p.id)}
              disabled={!mortgage && p.id !== 'settings'}
              aria-current={page === p.id ? 'page' : undefined}
            >
              {p.label}
            </button>
          ))}
        </nav>
        <div className="user">
          <span className="muted">
            {user!.username} · {user!.roles.join(', ').toLowerCase()}
          </span>
          <button className="btn ghost small" onClick={logout}>
            Log out
          </button>
        </div>
      </header>

      <PermissionsProvider permissions={user!.permissions}>
        <main className="content">
          {mortgage === undefined ? (
            <div className="muted">Loading…</div>
          ) : page === 'dashboard' && mortgage ? (
            <Dashboard />
          ) : page === 'entries' && mortgage ? (
            <Entries />
          ) : (
            <Settings mortgage={mortgage} onSaved={loadMortgage} />
          )}
        </main>
      </PermissionsProvider>
    </div>
  );
}
