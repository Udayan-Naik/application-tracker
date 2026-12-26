// Same localStorage key and attribute as the old page, so the choice carries over.
const THEME_KEY = "theme";

export function isDark(): boolean {
  return document.documentElement.getAttribute("data-theme") === "dark";
}

export function applyTheme(dark: boolean): void {
  document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
  document.documentElement.classList.toggle("dark", dark);
  localStorage.setItem(THEME_KEY, dark ? "dark" : "light");
}

// Called once before the first render to avoid a flash of the wrong theme.
export function initTheme(): void {
  const saved = localStorage.getItem(THEME_KEY);
  const dark = saved ? saved === "dark" : matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(dark);
}
