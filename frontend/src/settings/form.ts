import type { Profile, SearchPreferences } from "../types";
import { MAX_RUN_TIMES } from "../types";

// Trims, drops blanks, and removes duplicates ignoring case. Keeps the first spelling.
export function cleanList(items: string[]): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of items) {
    const v = raw.trim();
    if (!v) continue;
    const key = v.toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    out.push(v);
  }
  return out;
}

const TIME_RE = /^([01]\d|2[0-3]):([0-5]\d)$/;

// Returns a message for each problem. An empty array means the form can be saved.
export function validateSettings(profile: Profile, prefs: SearchPreferences): string[] {
  const errors: string[] = [];

  if (!Number.isInteger(profile.yearsExperience) || profile.yearsExperience < 0 || profile.yearsExperience > 50) {
    errors.push("Years of experience must be between 0 and 50.");
  }
  if (!Number.isInteger(prefs.dailyLimit) || prefs.dailyLimit < 1 || prefs.dailyLimit > 50) {
    errors.push("Daily limit must be between 1 and 50.");
  }
  if (!Number.isInteger(prefs.minScore) || prefs.minScore < 0 || prefs.minScore > 100) {
    errors.push("Minimum score must be between 0 and 100.");
  }
  if (prefs.runTimes.length < 1 || prefs.runTimes.length > MAX_RUN_TIMES) {
    errors.push(`Add between 1 and ${MAX_RUN_TIMES} run times.`);
  }
  if (prefs.runTimes.some((t) => !TIME_RE.test(t))) {
    errors.push("Run times must use 24-hour HH:mm format, e.g. 07:00.");
  }
  if (prefs.workModes.length === 0) errors.push("Pick at least one work mode.");
  if (prefs.jobTypes.length === 0) errors.push("Pick at least one job type.");
  if (prefs.sources.length === 0) errors.push("Pick at least one source.");
  if (prefs.locations.length === 0) errors.push("Add at least one location.");

  return errors;
}

// Normalizes list fields before sending. Times are sorted so the schedule reads in order.
export function normalizeForSave(
  profile: Profile,
  prefs: SearchPreferences
): { profile: Profile; prefs: SearchPreferences } {
  return {
    profile: {
      ...profile,
      skills: cleanList(profile.skills),
      targetTitles: cleanList(profile.targetTitles),
      mustHaveKeywords: cleanList(profile.mustHaveKeywords).map((k) => k.toLowerCase()),
      excludedKeywords: cleanList(profile.excludedKeywords).map((k) => k.toLowerCase()),
    },
    prefs: {
      ...prefs,
      locations: cleanList(prefs.locations),
      runTimes: cleanList(prefs.runTimes).sort(),
    },
  };
}
