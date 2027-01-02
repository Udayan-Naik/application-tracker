import { useEffect, useRef, useState } from "react";
import { api, ApiError } from "../api";
import type { RefreshResult, RefreshRun, TodayListing } from "../types";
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

const STAGE_LABEL: Record<string, string> = {
  STARTING: "Starting…",
  FETCHING: "Fetching postings…",
  PROCESSING: "Saving new postings…",
  RULE_SCORING: "Scoring against your profile…",
  AI_SCORING: "Asking the model to rank the shortlist…",
  SELECTING: "Choosing today's list…",
};

const POLL_INTERVAL_MS = 2000;

export function TodayPage({ onAuthLost }: { onAuthLost: () => void }) {
  const [listings, setListings] = useState<TodayListing[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [stage, setStage] = useState<string | null>(null);
  const [result, setResult] = useState<RefreshResult | null>(null);
  const [refreshError, setRefreshError] = useState<string | null>(null);
  const [removingId, setRemovingId] = useState<string | null>(null);
  const [applyingId, setApplyingId] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  // False once the page is gone, so polling loops stop instead of updating an unmounted component.
  const alive = useRef(true);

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

  // Polls a run until it finishes. Progress is shown as the run moves through its stages.
  async function watch(id: string) {
    while (alive.current) {
      const run = await api<RefreshRun>("GET", `/feed/refresh/${id}`);
      setStage(STAGE_LABEL[run.stage] ?? run.stage);
      if (run.state === "DONE") {
        setResult(run.result);
        await load();
        return;
      }
      if (run.state === "FAILED") {
        setRefreshError(`Refresh failed: ${run.error ?? "unknown error"}`);
        return;
      }
      await new Promise((resolve) => setTimeout(resolve, POLL_INTERVAL_MS));
    }
  }

  async function startOrResume() {
    setRefreshing(true);
    setRefreshError(null);
    try {
      let run: RefreshRun | null;
      try {
        run = await api<RefreshRun>("POST", "/feed/refresh");
      } catch (err) {
        // 409: a refresh is already running (for example, started from another tab). Follow that one.
        if (!(err instanceof ApiError && err.status === 409)) throw err;
        run = await api<RefreshRun | null>("GET", "/feed/refresh/current");
      }
      if (run) await watch(run.id);
    } catch (err) {
      handleError(err, (msg) => setRefreshError(`Refresh failed: ${msg}`));
    } finally {
      if (alive.current) {
        setRefreshing(false);
        setStage(null);
      }
    }
  }

  // Removes a posting. The backend fills the freed slot, so the list is reloaded to show the replacement.
  async function remove(l: TodayListing) {
    if (!window.confirm(`Remove "${l.title}" at ${l.company}? It won't come back in future refreshes.`)) return;
    setRemovingId(l.id);
    setActionError(null);
    try {
      await api<null>("DELETE", `/feed/listings/${l.id}`);
      await load();
    } catch (err) {
      handleError(err, (msg) => setActionError(`Could not remove this job: ${msg}`));
    } finally {
      if (alive.current) setRemovingId(null);
    }
  }

  // Records the application in the tracker. The listing stays on Today, marked as applied.
  async function markApplied(l: TodayListing) {
    setApplyingId(l.id);
    setActionError(null);
    try {
      await api<unknown>("POST", `/feed/listings/${l.id}/apply`);
      await load();
    } catch (err) {
      handleError(err, (msg) => setActionError(`Could not mark as applied: ${msg}`));
    } finally {
      if (alive.current) setApplyingId(null);
    }
  }

  useEffect(() => {
    alive.current = true;
    load();
    // Reattach to a refresh that was running when the page was reloaded.
    api<RefreshRun | null>("GET", "/feed/refresh/current")
      .then((run) => {
        if (!run) return;
        if (run.state === "DONE") setResult(run.result);
        if (run.state === "RUNNING") startOrResume();
      })
      .catch(() => {});
    return () => {
      alive.current = false;
    };
    // Runs once on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const errors = result ? Object.entries(result.fetch.errorsBySource) : [];

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-gray-500 dark:text-gray-400">
          {listings ? `${listings.length} job${listings.length === 1 ? "" : "s"} today` : ""}
        </p>
        <div className="flex items-center gap-3">
          {refreshing && stage && <span className="text-sm text-gray-500 dark:text-gray-400">{stage}</span>}
          <button
            type="button"
            onClick={startOrResume}
            disabled={refreshing}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {refreshing ? "Refreshing…" : "Refresh now"}
          </button>
        </div>
      </div>

      {result && (
        <div className="rounded-lg border border-gray-200 bg-white p-3 text-sm dark:border-gray-800 dark:bg-gray-900">
          Fetched {Object.values(result.fetch.fetchedBySource).reduce((a, b) => a + b, 0)} jobs,{" "}
          {result.fetch.newRawRows} new, {result.listingsCreated} added, {result.shownToday} shown today.
          {result.scoring.requested > 0 && (
            <div className="mt-1 text-gray-500 dark:text-gray-400">
              AI scored {result.scoring.scored} of {result.scoring.requested} shortlisted
              {result.scoring.quotaReached && " (model quota reached; the rest will run next time)"}.
            </div>
          )}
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
      {actionError && <p className="text-sm text-red-600">{actionError}</p>}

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
                {l.status === "APPLIED" ? (
                  <span className="font-medium text-green-600 dark:text-green-400">Applied</span>
                ) : (
                  <button
                    type="button"
                    onClick={() => markApplied(l)}
                    disabled={applyingId === l.id}
                    className="font-medium text-blue-600 hover:underline disabled:opacity-50 dark:text-blue-400"
                  >
                    {applyingId === l.id ? "Saving…" : "I applied"}
                  </button>
                )}
                {l.status !== "APPLIED" && (
                  <button
                    type="button"
                    onClick={() => remove(l)}
                    disabled={removingId === l.id}
                    className="font-medium text-red-600 hover:underline disabled:opacity-50 dark:text-red-400"
                  >
                    {removingId === l.id ? "Removing…" : "Remove"}
                  </button>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
