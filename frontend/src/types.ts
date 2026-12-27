export type WorkMode = "REMOTE" | "ON_SITE" | "HYBRID";
export type JobType = "FULL_TIME" | "CONTRACT";
// ADZUNA was dropped (its API is not free); the backend still accepts it for compatibility.
export type Source = "REMOTEOK" | "FREEHIRE";

export interface Profile {
  skills: string[];
  yearsExperience: number;
  mustHaveKeywords: string[];
  excludedKeywords: string[];
  targetTitles: string[];
}

export interface SearchPreferences {
  workModes: WorkMode[];
  jobTypes: JobType[];
  locations: string[];
  sources: Source[];
  dailyLimit: number;
  minScore: number;
  runTimes: string[];
}

export const WORK_MODE_OPTIONS: { value: WorkMode; label: string }[] = [
  { value: "REMOTE", label: "Remote" },
  { value: "HYBRID", label: "Hybrid" },
  { value: "ON_SITE", label: "On-site" },
];

export const JOB_TYPE_OPTIONS: { value: JobType; label: string }[] = [
  { value: "FULL_TIME", label: "Full-time" },
  { value: "CONTRACT", label: "Contract" },
];

export const SOURCE_OPTIONS: { value: Source; label: string }[] = [
  { value: "FREEHIRE", label: "freehire (India)" },
  { value: "REMOTEOK", label: "RemoteOK (remote, global)" },
];

export const MAX_RUN_TIMES = 6;

// Applications (the existing tracker).
export type ApplicationStatus = "APPLIED" | "INTERVIEWING" | "OFFER" | "REJECTED" | "SAVED";

export interface StatusChange {
  status: ApplicationStatus;
  changedAt: string;
}

export interface Application {
  id: string;
  title: string;
  company: string;
  location: string | null;
  experience: string | null;
  jobType: string | null;
  status: ApplicationStatus;
  source: string;
  url: string | null;
  firstSeenAt: string;
  history: StatusChange[];
}

// Today's feed (GET /feed/today and POST /feed/refresh).
export interface TodayListing {
  id: string;
  title: string;
  company: string;
  location: string | null;
  workMode: WorkMode | null;
  jobType: JobType | null;
  url: string | null;
  postedAt: string | null;
  status: string;
}

export interface RefreshResult {
  fetch: {
    fetchedBySource: Record<string, number>;
    errorsBySource: Record<string, string>;
    newRawRows: number;
  };
  listingsCreated: number;
  scoring: {
    requested: number;
    scored: number;
    skipped: number;
    quotaReached: boolean;
  };
  shownToday: number;
}

// A background refresh (POST /feed/refresh, GET /feed/refresh/{id}).
export interface RefreshRun {
  id: string;
  state: "RUNNING" | "DONE" | "FAILED";
  stage: string;
  startedAt: string;
  finishedAt: string | null;
  result: RefreshResult | null;
  error: string | null;
}

export const STATUS_LABELS: Record<ApplicationStatus, string> = {
  SAVED: "Saved",
  APPLIED: "In progress",
  INTERVIEWING: "Interviewing",
  REJECTED: "Rejected",
  OFFER: "Offer",
};
