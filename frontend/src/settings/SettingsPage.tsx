import { useEffect, useState, type FormEvent } from "react";
import { api, ApiError, clearToken } from "../api";
import {
  JOB_TYPE_OPTIONS,
  MAX_RUN_TIMES,
  SOURCE_OPTIONS,
  WORK_MODE_OPTIONS,
  type JobType,
  type Profile,
  type SearchPreferences,
  type Source,
  type WorkMode,
} from "../types";
import { SkillPicker, type SkillOption } from "./SkillPicker";
import { ChipInput } from "./ChipInput";
import { normalizeForSave, validateSettings } from "./form";

type Status =
  | { kind: "loading" }
  | { kind: "ready" }
  | { kind: "error"; message: string };

function toggle<T>(list: T[], item: T): T[] {
  return list.includes(item) ? list.filter((x) => x !== item) : [...list, item];
}

export function SettingsPage({ onAuthLost }: { onAuthLost: () => void }) {
  const [status, setStatus] = useState<Status>({ kind: "loading" });
  const [profile, setProfile] = useState<Profile | null>(null);
  const [prefs, setPrefs] = useState<SearchPreferences | null>(null);
  const [catalog, setCatalog] = useState<SkillOption[]>([]);
  const [errors, setErrors] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const [savedNote, setSavedNote] = useState(false);
  const [newTime, setNewTime] = useState("07:00");

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      api<Profile>("GET", "/profile"),
      api<SearchPreferences>("GET", "/search-preferences"),
      api<SkillOption[]>("GET", "/skills"),
    ])
      .then(([p, s, c]) => {
        if (cancelled) return;
        setProfile(p);
        setPrefs(s);
        setCatalog(c);
        setStatus({ kind: "ready" });
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        if (err instanceof ApiError && err.status === 401) return onAuthLost();
        if (err instanceof ApiError && err.status === 403) return onAuthLost();
        setStatus({ kind: "error", message: err instanceof Error ? err.message : "Could not load settings." });
      });
    return () => {
      cancelled = true;
    };
  }, [onAuthLost]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!profile || !prefs) return;

    const normalized = normalizeForSave(profile, prefs);
    const problems = validateSettings(normalized.profile, normalized.prefs);
    setErrors(problems);
    setSavedNote(false);
    if (problems.length > 0) return;

    setSaving(true);
    try {
      // Save both; the backend validates each and returns the stored values.
      const [p, s] = await Promise.all([
        api<Profile>("PUT", "/profile", normalized.profile),
        api<SearchPreferences>("PUT", "/search-preferences", normalized.prefs),
      ]);
      setProfile(p);
      setPrefs(s);
      setSavedNote(true);
    } catch (err) {
      if (err instanceof ApiError && (err.status === 401 || err.status === 403)) {
        clearToken();
        return onAuthLost();
      }
      setErrors([err instanceof Error ? err.message : "Save failed."]);
    } finally {
      setSaving(false);
    }
  }

  if (status.kind === "loading") return <p className="text-gray-500">Loading settings…</p>;
  if (status.kind === "error") return <p className="text-red-600">{status.message}</p>;
  if (!profile || !prefs) return null;

  const setP = <K extends keyof Profile>(key: K, value: Profile[K]) =>
    setProfile({ ...profile, [key]: value });
  const setS = <K extends keyof SearchPreferences>(key: K, value: SearchPreferences[K]) =>
    setPrefs({ ...prefs, [key]: value });

  const section = "rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-gray-900";
  const heading = "mb-4 text-lg font-semibold";
  const input =
    "w-full rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm dark:border-gray-700 dark:bg-gray-900";

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-5">
      <section className={section}>
        <h2 className={heading}>Profile</h2>
        <div className="flex flex-col gap-4">
          <SkillPicker
            label="Skills"
            catalog={catalog}
            values={profile.skills}
            onChange={(v) => setP("skills", v)}
          />
          <ChipInput
            label="Target titles"
            values={profile.targetTitles}
            onChange={(v) => setP("targetTitles", v)}
            placeholder="e.g. Backend Developer"
          />
          <ChipInput
            label="Must-have keywords"
            values={profile.mustHaveKeywords}
            onChange={(v) => setP("mustHaveKeywords", v)}
            placeholder="Listings without these are dropped"
          />
          <ChipInput
            label="Excluded keywords"
            values={profile.excludedKeywords}
            onChange={(v) => setP("excludedKeywords", v)}
            placeholder="Listings with these are dropped"
          />
          <label className="flex flex-col gap-1.5 text-sm font-medium text-gray-600 dark:text-gray-400">
            Years of experience
            <input
              type="number"
              min={0}
              max={50}
              value={profile.yearsExperience}
              onChange={(e) => setP("yearsExperience", Number(e.target.value))}
              className={`${input} max-w-[8rem]`}
            />
          </label>
        </div>
      </section>

      <section className={section}>
        <h2 className={heading}>Search</h2>
        <div className="flex flex-col gap-4">
          <fieldset className="flex flex-wrap gap-4">
            <legend className="mb-2 text-sm font-medium text-gray-600 dark:text-gray-400">Work modes</legend>
            {WORK_MODE_OPTIONS.map((o) => (
              <Check
                key={o.value}
                label={o.label}
                checked={prefs.workModes.includes(o.value as WorkMode)}
                onChange={() => setS("workModes", toggle(prefs.workModes, o.value as WorkMode))}
              />
            ))}
          </fieldset>

          <fieldset className="flex flex-wrap gap-4">
            <legend className="mb-2 text-sm font-medium text-gray-600 dark:text-gray-400">Job types</legend>
            {JOB_TYPE_OPTIONS.map((o) => (
              <Check
                key={o.value}
                label={o.label}
                checked={prefs.jobTypes.includes(o.value as JobType)}
                onChange={() => setS("jobTypes", toggle(prefs.jobTypes, o.value as JobType))}
              />
            ))}
          </fieldset>

          <ChipInput
            label="Locations"
            values={prefs.locations}
            onChange={(v) => setS("locations", v)}
            placeholder="e.g. India, Pune"
          />

          <fieldset className="flex flex-wrap gap-4">
            <legend className="mb-2 text-sm font-medium text-gray-600 dark:text-gray-400">Sources</legend>
            {SOURCE_OPTIONS.map((o) => (
              <Check
                key={o.value}
                label={o.label}
                checked={prefs.sources.includes(o.value as Source)}
                onChange={() => setS("sources", toggle(prefs.sources, o.value as Source))}
              />
            ))}
          </fieldset>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <label className="flex flex-col gap-1.5 text-sm font-medium text-gray-600 dark:text-gray-400">
              Daily limit (1–50)
              <input
                type="number"
                min={1}
                max={50}
                value={prefs.dailyLimit}
                onChange={(e) => setS("dailyLimit", Number(e.target.value))}
                className={input}
              />
            </label>
            <label className="flex flex-col gap-1.5 text-sm font-medium text-gray-600 dark:text-gray-400">
              Minimum score (0–100)
              <input
                type="number"
                min={0}
                max={100}
                value={prefs.minScore}
                onChange={(e) => setS("minScore", Number(e.target.value))}
                className={input}
              />
            </label>
          </div>
        </div>
      </section>

      <section className={section}>
        <h2 className={heading}>Daily runs</h2>
        <p className="mb-3 text-sm text-gray-500">
          {prefs.runTimes.length} run{prefs.runTimes.length === 1 ? "" : "s"} per day (up to {MAX_RUN_TIMES}), 24-hour time.
        </p>
        <ul className="mb-3 flex flex-wrap gap-2">
          {prefs.runTimes.map((t) => (
            <li
              key={t}
              className="inline-flex items-center gap-2 rounded-full border border-gray-300 px-3 py-1 text-sm dark:border-gray-700"
            >
              {t}
              <button
                type="button"
                aria-label={`Remove run at ${t}`}
                onClick={() => setS("runTimes", prefs.runTimes.filter((x) => x !== t))}
                className="text-gray-500 hover:text-red-600"
              >
                ×
              </button>
            </li>
          ))}
        </ul>
        <div className="flex items-center gap-2">
          <input
            type="time"
            value={newTime}
            onChange={(e) => setNewTime(e.target.value)}
            className="rounded-lg border border-gray-300 bg-white px-3 py-1.5 text-sm dark:border-gray-700 dark:bg-gray-900"
          />
          <button
            type="button"
            disabled={prefs.runTimes.length >= MAX_RUN_TIMES || !newTime}
            onClick={() => {
              if (!newTime || prefs.runTimes.includes(newTime)) return;
              setS("runTimes", [...prefs.runTimes, newTime].sort());
            }}
            className="rounded-lg border border-gray-300 px-3 py-1.5 text-sm hover:bg-gray-50 disabled:opacity-50 dark:border-gray-700 dark:hover:bg-gray-800"
          >
            Add time
          </button>
        </div>
      </section>

      {errors.length > 0 && (
        <ul className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300">
          {errors.map((e) => (
            <li key={e}>{e}</li>
          ))}
        </ul>
      )}

      <div className="flex items-center justify-end gap-4">
        {savedNote && (
          <span className="text-sm text-gray-600 dark:text-gray-400">Saved. Applies from the next daily run.</span>
        )}
        <button
          type="submit"
          disabled={saving}
          className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
        >
          {saving ? "Saving…" : "Save settings"}
        </button>
      </div>
    </form>
  );
}

function Check({ label, checked, onChange }: { label: string; checked: boolean; onChange: () => void }) {
  return (
    <label className="flex items-center gap-2 text-sm">
      <input type="checkbox" checked={checked} onChange={onChange} className="size-4" />
      {label}
    </label>
  );
}
