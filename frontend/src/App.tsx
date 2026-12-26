import { useCallback, useState, type FormEvent, type ReactNode } from "react";
import { BrowserRouter, NavLink, Navigate, Route, Routes } from "react-router-dom";
import { clearToken, getStoredToken, saveToken } from "./api";
import { ApplicationsPage } from "./applications/ApplicationsPage";
import { SettingsPage } from "./settings/SettingsPage";
import { TodayPage } from "./today/TodayPage";
import { applyTheme, isDark } from "./theme";

// One-time token entry. Kept in localStorage, shared with the old page.
function TokenGate({ onSaved }: { onSaved: () => void }) {
  const [value, setValue] = useState("");

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!value.trim()) return;
    saveToken(value);
    onSaved();
  }

  return (
    <form onSubmit={onSubmit} className="mx-auto mt-16 flex max-w-sm flex-col gap-3">
      <h2 className="text-lg font-semibold">Enter your API token</h2>
      <p className="text-sm text-gray-500">It's saved in this browser, so you only need to enter it once.</p>
      <input
        type="password"
        autoFocus
        value={value}
        onChange={(e) => setValue(e.target.value)}
        className="rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm dark:border-gray-700 dark:bg-gray-900"
      />
      <button
        type="submit"
        className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700"
      >
        Continue
      </button>
    </form>
  );
}

function ThemeToggle() {
  const [dark, setDark] = useState(isDark);
  return (
    <button
      type="button"
      onClick={() => {
        applyTheme(!dark);
        setDark(!dark);
      }}
      className="rounded-lg border border-gray-300 bg-white px-3 py-1.5 text-sm dark:border-gray-700 dark:bg-gray-900"
    >
      {dark ? "Light mode" : "Dark mode"}
    </button>
  );
}

function Shell({ children, showNav }: { children: ReactNode; showNav: boolean }) {
  const navClass = ({ isActive }: { isActive: boolean }) =>
    `text-sm ${isActive ? "font-semibold text-blue-600 dark:text-blue-400" : "text-gray-600 hover:underline dark:text-gray-400"}`;

  return (
    <div className="min-h-screen bg-gray-50 text-gray-900 dark:bg-gray-950 dark:text-gray-100">
      <header className="mx-auto flex max-w-[1800px] flex-wrap items-center justify-between gap-4 px-6 pt-6 lg:px-10">
        <div className="flex items-center gap-6">
          <h1 className="text-2xl font-semibold">Job Tracker</h1>
          {showNav && (
            <nav className="flex gap-4">
              <NavLink to="/today" className={navClass}>Today</NavLink>
              <NavLink to="/applications" className={navClass}>Applications</NavLink>
              <NavLink to="/settings" className={navClass}>Settings</NavLink>
            </nav>
          )}
        </div>
        <ThemeToggle />
      </header>
      <main className="mx-auto max-w-[1800px] px-6 pb-16 pt-6 lg:px-10">{children}</main>
    </div>
  );
}

export default function App() {
  const [hasToken, setHasToken] = useState(() => getStoredToken() !== null);

  const onAuthLost = useCallback(() => {
    clearToken();
    setHasToken(false);
  }, []);

  return (
    <BrowserRouter basename="/app">
      {hasToken ? (
        <Shell showNav>
          <Routes>
            <Route path="/" element={<Navigate to="/today" replace />} />
            <Route path="/today" element={<TodayPage onAuthLost={onAuthLost} />} />
            <Route path="/applications" element={<ApplicationsPage onAuthLost={onAuthLost} />} />
            <Route path="/settings" element={<SettingsPage onAuthLost={onAuthLost} />} />
            <Route path="*" element={<Navigate to="/applications" replace />} />
          </Routes>
        </Shell>
      ) : (
        <Shell showNav={false}>
          <TokenGate onSaved={() => setHasToken(true)} />
        </Shell>
      )}
    </BrowserRouter>
  );
}
