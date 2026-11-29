"use client";

import { useSyncExternalStore } from "react";
import { ROLE_EVENT, ROLE_KEY, SAVED_EVENT, SAVED_KEY, readRole, type Role } from "./roles";

// Browser-only values (role, saved items, theme) read with useSyncExternalStore:
// the server render uses the default, and the browser switches to the stored value after loading.

function subscribe(eventName: string) {
  return (onChange: () => void) => {
    window.addEventListener(eventName, onChange);
    window.addEventListener("storage", onChange); // other tabs
    return () => {
      window.removeEventListener(eventName, onChange);
      window.removeEventListener("storage", onChange);
    };
  };
}

const subscribeRole = subscribe(ROLE_EVENT);
const subscribeSaved = subscribe(SAVED_EVENT);
const subscribeTheme = subscribe("ainews:theme-changed");

export function useRole(): Role {
  return useSyncExternalStore(subscribeRole, readRole, () => "everyone");
}

export function setRole(role: Role) {
  try {
    localStorage.setItem(ROLE_KEY, role);
  } catch {
    /* ignore */
  }
  window.dispatchEvent(new Event(ROLE_EVENT));
}

/** The raw saved-items string; a string keeps the snapshot stable between renders. */
export function useSavedRaw(): string {
  return useSyncExternalStore(
    subscribeSaved,
    () => {
      try {
        return localStorage.getItem(SAVED_KEY) ?? "{}";
      } catch {
        return "{}";
      }
    },
    () => "{}",
  );
}

export function useDarkTheme(): boolean {
  return useSyncExternalStore(
    subscribeTheme,
    () => document.documentElement.classList.contains("dark"),
    () => false,
  );
}

export function setDarkTheme(dark: boolean) {
  document.documentElement.classList.toggle("dark", dark);
  try {
    localStorage.setItem("ainews:theme", dark ? "dark" : "light");
  } catch {
    /* ignore */
  }
  window.dispatchEvent(new Event("ainews:theme-changed"));
}
