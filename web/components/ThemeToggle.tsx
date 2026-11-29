"use client";

import { setDarkTheme, useDarkTheme } from "@/lib/store";

export default function ThemeToggle() {
  const dark = useDarkTheme();
  return (
    <button
      type="button"
      onClick={() => setDarkTheme(!dark)}
      className="rounded-md border border-line px-2 py-1 text-sm text-ink hover:border-accent"
      aria-label={dark ? "Switch to light mode" : "Switch to dark mode"}
    >
      {dark ? "☀" : "☾"}
    </button>
  );
}
