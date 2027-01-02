import { useMemo, useState } from "react";

export type SkillOption = { tag: string; label: string; category: string };

type Props = {
  label: string;
  catalog: SkillOption[];
  values: string[];
  onChange: (values: string[]) => void;
};

/**
 * Searchable multi-select over the fixed skill catalog. Only catalog tags can be picked, so the
 * stored value always matches what freehire uses. Saved tags that are no longer in the catalog are
 * still shown, flagged, so the user can remove them before saving.
 */
export function SkillPicker({ label, catalog, values, onChange }: Props) {
  const [query, setQuery] = useState("");

  const labelFor = useMemo(() => new Map(catalog.map((s) => [s.tag, s.label])), [catalog]);

  const matches = useMemo(() => {
    const q = query.trim().toLowerCase();
    return catalog
      .filter((s) => !values.includes(s.tag))
      .filter((s) => !q || s.label.toLowerCase().includes(q) || s.tag.includes(q))
      .slice(0, 12);
  }, [catalog, values, query]);

  const add = (tag: string) => {
    onChange([...values, tag]);
    setQuery("");
  };
  const remove = (tag: string) => onChange(values.filter((v) => v !== tag));

  const chip =
    "inline-flex items-center gap-2 rounded-full border px-3 py-1 text-sm";

  return (
    <div className="flex flex-col gap-2">
      <span className="text-sm font-medium text-gray-600 dark:text-gray-400">{label}</span>

      <ul className="flex flex-wrap gap-2">
        {values.map((tag) => {
          const known = labelFor.has(tag);
          return (
            <li
              key={tag}
              className={`${chip} ${
                known
                  ? "border-gray-300 dark:border-gray-700"
                  : "border-amber-400 bg-amber-50 text-amber-800 dark:border-amber-700 dark:bg-amber-950 dark:text-amber-300"
              }`}
            >
              {known ? labelFor.get(tag) : `${tag} (no longer available)`}
              <button
                type="button"
                aria-label={`Remove ${known ? labelFor.get(tag) : tag}`}
                onClick={() => remove(tag)}
                className="text-gray-500 hover:text-red-600"
              >
                ×
              </button>
            </li>
          );
        })}
      </ul>

      <input
        type="text"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="Search skills"
        aria-label={`Search ${label.toLowerCase()}`}
        className="w-full rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm dark:border-gray-700 dark:bg-gray-900"
      />

      {matches.length > 0 && (
        <ul className="flex flex-wrap gap-2">
          {matches.map((s) => (
            <li key={s.tag}>
              <button
                type="button"
                onClick={() => add(s.tag)}
                className="rounded-full border border-gray-300 px-3 py-1 text-sm hover:bg-gray-50 dark:border-gray-700 dark:hover:bg-gray-800"
              >
                + {s.label}
              </button>
            </li>
          ))}
        </ul>
      )}
      {matches.length === 0 && query.trim() !== "" && (
        <p className="text-sm text-gray-500">No skills match “{query.trim()}”.</p>
      )}
    </div>
  );
}
