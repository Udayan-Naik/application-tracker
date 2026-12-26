import type { Application } from "../types";

export type SortKey = "company" | "title" | "firstSeenAt" | "status" | "experience" | "jobType" | "location";

export function formatDate(iso: string | null | undefined): string {
  if (!iso) return "";
  return new Date(iso).toLocaleDateString("en-IN", { day: "2-digit", month: "2-digit", year: "numeric" });
}

export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" });
}

export function counts(apps: Application[]) {
  const progress = apps.filter((a) => a.status === "APPLIED").length;
  const rejected = apps.filter((a) => a.status === "REJECTED").length;
  return { total: apps.length, progress, rejected, other: apps.length - progress - rejected };
}

// Same matching as the old page: free-text search over several fields, optional status filter,
// then a case-insensitive string sort on the chosen column.
export function filterAndSort(
  apps: Application[],
  query: string,
  status: string,
  sortKey: SortKey,
  ascending: boolean
): Application[] {
  const q = query.trim().toLowerCase();
  const list = apps.filter((a) => {
    if (status && a.status !== status) return false;
    if (!q) return true;
    return [a.company, a.title, a.location, a.experience, a.jobType].some((v) =>
      (v ?? "").toLowerCase().includes(q)
    );
  });

  const value = (a: Application): string => String(a[sortKey] ?? "").toLowerCase();
  list.sort((a, b) => {
    const av = value(a);
    const bv = value(b);
    if (av < bv) return ascending ? -1 : 1;
    if (av > bv) return ascending ? 1 : -1;
    return 0;
  });
  return list;
}
