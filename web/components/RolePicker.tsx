"use client";

import { ROLES, type Role } from "@/lib/roles";
import { setRole, useRole } from "@/lib/store";

export default function RolePicker() {
  const role = useRole();
  return (
    <label className="flex items-center gap-2 text-sm text-muted">
      <span className="hidden sm:inline">I&apos;m a</span>
      <select
        value={role}
        onChange={(e) => setRole(e.target.value as Role)}
        className="rounded-md border border-line bg-paper px-2 py-1 text-sm text-ink focus:border-accent focus:outline-none"
        aria-label="Show stories for role"
      >
        {ROLES.map((r) => (
          <option key={r.id} value={r.id}>
            {r.label}
          </option>
        ))}
      </select>
    </label>
  );
}
