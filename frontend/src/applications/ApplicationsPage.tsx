import { useEffect, useMemo, useState } from "react";
import { api, ApiError } from "../api";
import { STATUS_LABELS, type Application, type ApplicationStatus } from "../types";
import { EditDialog, type ApplicationEdit } from "./EditDialog";
import { counts, filterAndSort, formatDate, formatDateTime, type SortKey } from "./logic";

const STATUS_FILTER_OPTIONS: ApplicationStatus[] = ["APPLIED", "REJECTED", "INTERVIEWING", "OFFER", "SAVED"];
const STATUS_ORDER = Object.keys(STATUS_LABELS) as ApplicationStatus[];

const COLUMNS: { key: SortKey | null; label: string }[] = [
  { key: "company", label: "Company" },
  { key: "title", label: "Position" },
  { key: "firstSeenAt", label: "Applied" },
  { key: "status", label: "Status" },
  { key: "experience", label: "Experience" },
  { key: "jobType", label: "Job type" },
  { key: "location", label: "Location" },
  { key: null, label: "Link" },
];

// Small colored dot plus label, instead of a filled pill.
// Palette B status colors, one shade for light mode and one for dark mode.
const STATUS_DOT: Record<ApplicationStatus, string> = {
  APPLIED: "bg-sky-600 dark:bg-sky-400",
  INTERVIEWING: "bg-amber-600 dark:bg-amber-400",
  OFFER: "bg-green-700 dark:bg-green-400",
  REJECTED: "bg-red-700 dark:bg-red-400",
  SAVED: "bg-stone-400 dark:bg-stone-500",
};

function StatusDot({ status }: { status: ApplicationStatus }) {
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <span className={`size-2 rounded-full ${STATUS_DOT[status] ?? "bg-stone-400"}`} aria-hidden="true" />
      {STATUS_LABELS[status] ?? status}
    </span>
  );
}

export function ApplicationsPage({ onAuthLost }: { onAuthLost: () => void }) {
  const [apps, setApps] = useState<Application[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("");
  const [sortKey, setSortKey] = useState<SortKey>("firstSeenAt");
  const [ascending, setAscending] = useState(false);
  const [expanded, setExpanded] = useState<Set<string>>(new Set());
  const [rowErrors, setRowErrors] = useState<Record<string, string>>({});
  const [editing, setEditing] = useState<Application | null>(null);

  // Auth errors send the user back to the token screen; other errors go to the callback.
  function handleError(err: unknown, onOther: (msg: string) => void) {
    if (err instanceof ApiError && (err.status === 401 || err.status === 403)) return onAuthLost();
    onOther(err instanceof Error ? err.message : "Something went wrong.");
  }

  async function reload() {
    const list = await api<Application[]>("GET", "/applications");
    setApps(list);
    setLoadError(null);
  }

  useEffect(() => {
    reload().catch((err) =>
      handleError(err, (msg) => setLoadError(`Could not load applications: ${msg}. Is the backend running?`))
    );
    // Runs once on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const visible = useMemo(
    () => (apps ? filterAndSort(apps, query, status, sortKey, ascending) : []),
    [apps, query, status, sortKey, ascending]
  );
  const c = useMemo(() => counts(apps ?? []), [apps]);

  function setRowError(id: string, msg: string) {
    setRowErrors((prev) => ({ ...prev, [id]: msg }));
  }

  async function changeStatus(id: string, next: ApplicationStatus) {
    setRowError(id, "");
    try {
      await api("PATCH", `/applications/${encodeURIComponent(id)}/status`, { status: next });
      await reload();
    } catch (err) {
      handleError(err, (msg) => setRowError(id, `Could not change status: ${msg}`));
      reload().catch(() => {});
    }
  }

  async function remove(app: Application) {
    if (!confirm(`Delete ${app.company} – ${app.title}? This also removes its status history. It can't be undone.`)) return;
    setRowError(app.id, "");
    try {
      await api("DELETE", `/applications/${encodeURIComponent(app.id)}`);
      setExpanded((prev) => {
        const next = new Set(prev);
        next.delete(app.id);
        return next;
      });
      await reload();
    } catch (err) {
      handleError(err, (msg) => setRowError(app.id, `Could not delete: ${msg}`));
    }
  }

  async function saveEdit(body: ApplicationEdit) {
    if (!editing) return;
    await api("PUT", `/applications/${encodeURIComponent(editing.id)}`, body);
    setEditing(null);
    await reload();
  }

  function sortBy(key: SortKey) {
    if (key === sortKey) setAscending(!ascending);
    else {
      setSortKey(key);
      setAscending(true);
    }
  }

  function toggleRow(id: string) {
    setExpanded((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  const tiles = [
    { label: "Total", value: c.total },
    { label: "In progress", value: c.progress },
    { label: "Rejected", value: c.rejected },
    { label: "Other", value: c.other },
  ];

  return (
    <div className="flex flex-col gap-4">
      <section className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
        {tiles.map((t) => (
          <div key={t.label} className="rounded-lg bg-gray-100 px-3.5 py-3 dark:bg-gray-800/50">
            <div className="text-sm text-gray-500 dark:text-gray-400">{t.label}</div>
            <div className="mt-0.5 text-2xl font-medium">{apps ? t.value : "–"}</div>
          </div>
        ))}
      </section>

      <section className="flex flex-wrap gap-2">
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search company, position, location"
          aria-label="Search applications"
          className="min-w-[14rem] flex-1 rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm dark:border-gray-800 dark:bg-gray-900"
        />
        <select
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          aria-label="Filter by status"
          className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm dark:border-gray-800 dark:bg-gray-900"
        >
          <option value="">All statuses</option>
          {STATUS_FILTER_OPTIONS.map((s) => (
            <option key={s} value={s}>
              {STATUS_LABELS[s]}
            </option>
          ))}
        </select>
      </section>

      {loadError ? (
        <p className="rounded-xl border border-red-200 bg-red-50 p-6 text-center text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300">
          {loadError}
        </p>
      ) : apps === null ? (
        <p className="p-6 text-center text-gray-500">Loading…</p>
      ) : apps.length === 0 ? (
        <p className="p-6 text-center text-gray-500">No applications yet.</p>
      ) : visible.length === 0 ? (
        <p className="p-6 text-center text-gray-500">No applications match the current filters.</p>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-gray-900">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="bg-gray-100 text-gray-500 dark:bg-gray-800/50 dark:text-gray-400">
                {COLUMNS.map((col) => (
                  <th
                    key={col.label}
                    onClick={col.key ? () => sortBy(col.key!) : undefined}
                    className={`whitespace-nowrap px-3 py-2.5 text-left font-medium ${col.key ? "cursor-pointer select-none" : ""}`}
                  >
                    {col.label}
                    {col.key === sortKey && (ascending ? " ▲" : " ▼")}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {visible.map((app) => (
                <RowGroup
                  key={app.id}
                  app={app}
                  open={expanded.has(app.id)}
                  error={rowErrors[app.id]}
                  onToggle={() => toggleRow(app.id)}
                  onStatus={(s) => changeStatus(app.id, s)}
                  onEdit={() => setEditing(app)}
                  onDelete={() => remove(app)}
                />
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && <EditDialog application={editing} onSave={saveEdit} onClose={() => setEditing(null)} />}
    </div>
  );
}

interface RowProps {
  app: Application;
  open: boolean;
  error?: string;
  onToggle: () => void;
  onStatus: (s: ApplicationStatus) => void;
  onEdit: () => void;
  onDelete: () => void;
}

function RowGroup({ app, open, error, onToggle, onStatus, onEdit, onDelete }: RowProps) {
  const cell = "border-t border-gray-200 px-3 py-2.5 align-top dark:border-gray-800";
  const muted = "text-gray-500 dark:text-gray-400";

  return (
    <>
      <tr onClick={onToggle} className="cursor-pointer hover:bg-gray-50 dark:hover:bg-gray-800/40">
        <td className={cell}>{app.company}</td>
        <td className={cell}>{app.title}</td>
        <td className={`${cell} ${muted}`}>{formatDate(app.firstSeenAt)}</td>
        <td className={cell}>
          <StatusDot status={app.status} />
        </td>
        <td className={`${cell} ${muted}`}>{app.experience}</td>
        <td className={`${cell} ${muted}`}>{app.jobType}</td>
        <td className={`${cell} ${muted}`}>{app.location}</td>
        <td className={cell} onClick={(e) => e.stopPropagation()}>
          {app.url && (
            <a href={app.url} target="_blank" rel="noopener" className="text-blue-600 hover:underline dark:text-blue-400">
              Open
            </a>
          )}
        </td>
      </tr>
      {open && (
        <tr className="bg-gray-50 dark:bg-gray-950/50">
          <td colSpan={8} className={`${cell} text-sm`}>
            <div className={muted}>
              Source: {app.source}
              {app.url && (
                <>
                  {" · "}
                  <a href={app.url} target="_blank" rel="noopener" className="text-blue-600 hover:underline dark:text-blue-400">
                    {app.url}
                  </a>
                </>
              )}
            </div>
            <ul className={`mt-2 space-y-0.5 text-sm ${muted}`}>
              {app.history.length === 0 && <li>No history</li>}
              {app.history.map((h, i) => (
                <li key={`${h.changedAt}-${i}`}>
                  {STATUS_LABELS[h.status] ?? h.status} · {formatDateTime(h.changedAt)}
                </li>
              ))}
            </ul>
            <div className="mt-3 flex flex-wrap items-center gap-3" onClick={(e) => e.stopPropagation()}>
              <label className={`flex items-center gap-2 text-sm ${muted}`}>
                Status
                <select
                  value={app.status}
                  onChange={(e) => onStatus(e.target.value as ApplicationStatus)}
                  className="rounded-lg border border-gray-200 bg-white px-2 py-1 text-sm dark:border-gray-800 dark:bg-gray-900"
                >
                  {STATUS_ORDER.map((s) => (
                    <option key={s} value={s}>
                      {STATUS_LABELS[s]}
                    </option>
                  ))}
                </select>
              </label>
              <button
                type="button"
                onClick={onEdit}
                className="rounded-lg border border-gray-300 px-3 py-1 text-sm hover:bg-gray-100 dark:border-gray-700 dark:hover:bg-gray-800"
              >
                Edit details
              </button>
              <button
                type="button"
                onClick={onDelete}
                className="rounded-lg border border-gray-300 px-3 py-1 text-sm text-red-600 hover:bg-gray-100 dark:border-gray-700 dark:hover:bg-gray-800"
              >
                Delete
              </button>
            </div>
            {error && <p className="mt-2 text-sm text-red-600">{error}</p>}
          </td>
        </tr>
      )}
    </>
  );
}
