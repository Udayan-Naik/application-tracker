import { useEffect, useState } from "react";
import { api, ApiError } from "../api";
import type { RefreshResult, TodayListing } from "../types";
import { formatDate } from "../applications/logic";

const WORK_MODE_LABEL: Record<string, string> = {
  REMOTE: "Remote",
  HYBRID: "Hybrid",
  ON_SITE: "On-site",
};

const JOB_TYPE_LABEL: Record<string, string> = {
  FULL_TIME: "Full-time",
  CONTRACT: "Contract",
};

export function TodayPage({ onAuthLost }: { onAuthLost: () => void }) {
  const [listings, setListings] = useState<TodayListing[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [result, setResult] = useState<RefreshResult | null>(null);
  const [refreshError, setRefreshError] = useState<string | null>(null);

  function handleError(err: unknown, onOther: (msg: string) => void) {
    if (err instanceof ApiError && (err.status === 401 || err.status === 403)) return onAuthLost();
    onOther(err instanceof Error ? err.message : "Something went wrong.");
  }

  async function load() {
    try {
      setListings(await api<TodayListing[]>("GET", "/feed/today"));
      setLoadError(null);
    } catch (err) {
      handleError(err, (msg) => setLoadError(`Could not load today's jobs: ${msg}`));
    }
  }

  async function refresh() {
    setRefreshing(true);
    setRefreshError(null);
    try {
      setResult(await api<RefreshResult>("POST", "/feed/refresh"));
      await load();
    } catch (err) {
      handleError(err, (msg) => setRefreshError(`Refresh failed: ${msg}`));
    } finally {
      setRefreshing(false);
    }
  }

  useEffect(() => {
    load();
    // Loads once on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const errors = result ? Object.entries(result.fetch.errorsBySource) : [];

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-gray-500 dark:text-gray-400">
          {listings ? `${listings.length} job${listings.length === 1 ? "" : "s"} today` : ""}
        </p>
        <button
          type="button"
          onClick={refresh}
          disabled={refreshing}
          className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
        >
          {refreshing ? "Refreshing…" : "Refresh now"}
        </button>
      </div>

      {result && (
        <div className="rounded-lg border border-gray-200 bg-white p-3 text-sm dark:border-gray-800 dark:bg-gray-900">
          Fetched {Object.values(result.fetch.fetchedBySource).reduce((a, b) => a + b, 0)} jobs,
          {" "}
          {result.fetch.newRawRows} new, {result.listingsCreated} added, {result.shownToday} shown today.
          {errors.length > 0 && (
            <ul className="mt-2 list-disc pl-5 text-red-600 dark:text-red-400">
              {errors.map(([source, message]) => (
                <li key={source}>
                  {source}: {message}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
      {refreshError && <p className="text-sm text-red-600">{refreshError}</p>}

      {loadError ? (
        <p className="rounded-xl border border-red-200 bg-red-50 p-6 text-center text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300">
          {loadError}
        </p>
      ) : listings === null ? (
        <p className="p-6 text-center text-gray-500">Loading…</p>
      ) : listings.length === 0 ? (
        <p className="p-6 text-center text-gray-500">No jobs for today yet. Use Refresh now to fetch them.</p>
      ) : (
        <ul className="flex flex-col gap-2.5">
          {listings.map((l) => (
            <li
              key={l.id}
              className="flex flex-col gap-1.5 rounded-xl border border-gray-200 bg-white p-4 sm:flex-row sm:items-start sm:justify-between dark:border-gray-800 dark:bg-gray-900"
            >
              <div className="min-w-0">
                <div className="text-base font-medium">{l.title}</div>
                <div className="text-sm text-gray-600 dark:text-gray-400">{l.company}</div>
                <div className="mt-1 text-[13px] text-gray-500 dark:text-gray-400">
                  {[l.location, l.workMode && WORK_MODE_LABEL[l.workMode], l.jobType && JOB_TYPE_LABEL[l.jobType]]
                    .filter(Boolean)
                    .join(" · ")}
                </div>
              </div>
              <div className="flex shrink-0 items-center gap-4 text-sm text-gray-500 dark:text-gray-400">
                {l.postedAt && <span>Posted {formatDate(l.postedAt)}</span>}
                {l.url && (
                  <a
                    href={l.url}
                    target="_blank"
                    rel="noopener"
                    className="font-medium text-blue-600 hover:underline dark:text-blue-400"
                  >
                    Open
                  </a>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
