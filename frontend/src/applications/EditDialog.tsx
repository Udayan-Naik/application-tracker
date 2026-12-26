import { useState, type FormEvent } from "react";
import type { Application } from "../types";

export interface ApplicationEdit {
  company: string;
  title: string;
  location: string | null;
  experience: string | null;
  jobType: string | null;
  url: string | null;
}

const JOB_TYPES = ["", "Hybrid", "Remote", "On-site"];
const input =
  "w-full rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm dark:border-gray-700 dark:bg-gray-900";

interface Props {
  application: Application;
  onSave: (body: ApplicationEdit) => Promise<void>;
  onClose: () => void;
}

export function EditDialog({ application, onSave, onClose }: Props) {
  const [form, setForm] = useState({
    company: application.company ?? "",
    title: application.title ?? "",
    location: application.location ?? "",
    experience: application.experience ?? "",
    jobType: application.jobType ?? "",
    url: application.url ?? "",
  });
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const set = (key: keyof typeof form) => (e: { target: { value: string } }) =>
    setForm({ ...form, [key]: e.target.value });

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!form.company.trim() || !form.title.trim()) {
      setError("Company and position are required.");
      return;
    }
    setSaving(true);
    try {
      await onSave({
        company: form.company.trim(),
        title: form.title.trim(),
        location: form.location.trim() || null,
        experience: form.experience.trim() || null,
        jobType: form.jobType || null,
        url: form.url.trim() || null,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : "Save failed.");
      setSaving(false);
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4"
      onClick={onClose}
      onKeyDown={(e) => e.key === "Escape" && onClose()}
    >
      <form
        onSubmit={submit}
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-xl rounded-xl border border-gray-200 bg-white p-5 shadow-xl dark:border-gray-800 dark:bg-gray-900"
      >
        <h2 className="mb-4 text-lg font-semibold">Edit application</h2>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <label className="flex flex-col gap-1 text-sm text-gray-600 dark:text-gray-400">
            Company
            <input className={input} value={form.company} onChange={set("company")} maxLength={300} required />
          </label>
          <label className="flex flex-col gap-1 text-sm text-gray-600 dark:text-gray-400">
            Position
            <input className={input} value={form.title} onChange={set("title")} maxLength={500} required />
          </label>
          <label className="flex flex-col gap-1 text-sm text-gray-600 dark:text-gray-400">
            Location
            <input className={input} value={form.location} onChange={set("location")} maxLength={300} />
          </label>
          <label className="flex flex-col gap-1 text-sm text-gray-600 dark:text-gray-400">
            Experience
            <input className={input} value={form.experience} onChange={set("experience")} maxLength={100} />
          </label>
          <label className="flex flex-col gap-1 text-sm text-gray-600 dark:text-gray-400">
            Job type
            <select className={input} value={form.jobType} onChange={set("jobType")}>
              {JOB_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t || "Not set"}
                </option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-sm text-gray-600 dark:text-gray-400 sm:col-span-2">
            Link
            <input className={input} type="url" value={form.url} onChange={set("url")} maxLength={2000} />
          </label>
        </div>
        {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
        <div className="mt-5 flex justify-end gap-3">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-gray-300 px-4 py-2 text-sm dark:border-gray-700"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={saving}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {saving ? "Saving…" : "Save"}
          </button>
        </div>
      </form>
    </div>
  );
}
