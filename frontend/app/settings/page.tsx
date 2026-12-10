"use client";

import { useEffect, useState } from "react";
import { TopBar } from "@/components/topbar";
import { LoadingSpinner } from "@/components/LoadingSpinner";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { formatRole, toBackendRole } from "@/lib/utils";
import type { RbacMatrixRow, RbacPermission } from "@/lib/types";

interface GeneralSettings {
  depotName: string;
  currency: string;
  distanceUnit: string;
}

const PERMISSION_SYMBOL: Record<RbacPermission, string> = {
  full: "✓",
  view: "view",
  none: "—",
};

const MODULES: { key: keyof Omit<RbacMatrixRow, "role">; label: string }[] = [
  { key: "fleet", label: "Fleet" },
  { key: "drivers", label: "Drivers" },
  { key: "trips", label: "Trips" },
  { key: "fuelExpenses", label: "Fuel/Exp" },
  { key: "analytics", label: "Analytics" },
];

export default function SettingsPage() {
  const { user } = useAuth();
  const isFleetManager = user ? toBackendRole(user.role) === "FLEET_MANAGER" : false;

  const [settings, setSettings] = useState<GeneralSettings | null>(null);
  const [rbacMatrix, setRbacMatrix] = useState<RbacMatrixRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  const [savingRbac, setSavingRbac] = useState(false);

  useEffect(() => {
    Promise.all([
      apiFetch<GeneralSettings>(API_ENDPOINTS.settings.general),
      apiFetch<RbacMatrixRow[]>(API_ENDPOINTS.settings.rbacMatrix),
    ])
      .then(([s, matrix]) => {
        setSettings(s);
        setRbacMatrix(matrix);
      })
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load settings"))
      .finally(() => setLoading(false));
  }, []);

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    if (!settings) return;
    setSaveError(null);
    setSaveMessage(null);
    setSaving(true);
    try {
      const updated = await apiFetch<GeneralSettings>(API_ENDPOINTS.settings.general, {
        method: "PATCH",
        body: JSON.stringify(settings),
      });
      setSettings(updated);
      setSaveMessage("Settings saved");
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : "Could not save settings");
    } finally {
      setSaving(false);
    }
  }

  function updatePermission(
    roleIndex: number,
    moduleKey: keyof Omit<RbacMatrixRow, "role">,
    value: RbacPermission
  ) {
    setRbacMatrix((prev) =>
      prev.map((row, idx) => (idx === roleIndex ? { ...row, [moduleKey]: value } : row))
    );
  }

  async function handleSaveRbac() {
    setSaveError(null);
    setSaveMessage(null);
    setSavingRbac(true);
    try {
      const updated = await apiFetch<RbacMatrixRow[]>(API_ENDPOINTS.settings.rbacMatrix, {
        method: "PATCH",
        body: JSON.stringify(rbacMatrix),
      });
      setRbacMatrix(updated);
      setSaveMessage("RBAC permissions saved");
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : "Could not save RBAC matrix");
    } finally {
      setSavingRbac(false);
    }
  }

  return (
    <div>
      <TopBar searchPlaceholder="Search settings..." />

      <div className="p-6 space-y-6">
        {error && (
          <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
            {error}
          </div>
        )}
        {saveMessage && (
          <div className="rounded-md border border-green-500/30 bg-green-500/10 p-3 text-sm text-green-500">
            {saveMessage}
          </div>
        )}

        {/* General settings */}
        <div className="rounded-md border border-border bg-card p-4">
          <h3 className="mb-4 text-sm font-medium text-foreground">General</h3>
          {loading || !settings ? (
            <div className="h-24 animate-pulse rounded-md bg-muted" />
          ) : (
            <form onSubmit={handleSave} className="space-y-3 max-w-md">
              {saveError && (
                <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                  {saveError}
                </div>
              )}

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Depot Name</label>
                <Input
                  disabled={!isFleetManager}
                  value={settings.depotName}
                  onChange={(e) => setSettings({ ...settings, depotName: e.target.value })}
                />
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Currency</label>
                <Select
                  disabled={!isFleetManager}
                  value={settings.currency}
                  onValueChange={(v) => setSettings({ ...settings, currency: v ?? "" })}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="INR">INR (₹)</SelectItem>
                    <SelectItem value="USD">USD ($)</SelectItem>
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Distance Unit</label>
                <Select
                  disabled={!isFleetManager}
                  value={settings.distanceUnit}
                  onValueChange={(v) => setSettings({ ...settings, distanceUnit: v ?? "" })}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="km">Kilometers</SelectItem>
                    <SelectItem value="mi">Miles</SelectItem>
                  </SelectContent>
                </Select>
              </div>

              {isFleetManager && (
                <Button type="submit" disabled={saving}>
                  {saving ? "Saving…" : "Save changes"}
                </Button>
              )}
            </form>
          )}
        </div>

        {/* RBAC matrix (desktop) */}
        <div className="hidden rounded-md border border-border bg-card md:block">
          <div className="flex items-center justify-between border-b border-border px-4 py-3">
            <h3 className="text-sm font-medium text-foreground">Role-Based Access (RBAC)</h3>
            {isFleetManager && (
              <Button size="sm" onClick={handleSaveRbac} disabled={loading || savingRbac}>
                {savingRbac ? "Saving…" : "Save RBAC"}
              </Button>
            )}
          </div>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Role</TableHead>
                {MODULES.map((m) => (
                  <TableHead key={m.key}>{m.label}</TableHead>
                ))}
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={MODULES.length + 1}>
                    <LoadingSpinner />
                  </TableCell>
                </TableRow>
              ) : (
                rbacMatrix.map((row, idx) => (
                  <TableRow key={row.role}>
                    <TableCell className="font-medium text-foreground">
                      {formatRole(row.role)}
                    </TableCell>
                    {MODULES.map((m) => (
                      <TableCell key={m.key}>
                        {isFleetManager ? (
                          <Select
                            value={row[m.key]}
                            onValueChange={(v) =>
                              updatePermission(idx, m.key, (v ?? "none") as RbacPermission)
                            }
                          >
                            <SelectTrigger className="w-24">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="full">✓ full</SelectItem>
                              <SelectItem value="view">view</SelectItem>
                              <SelectItem value="none">— none</SelectItem>
                            </SelectContent>
                          </Select>
                        ) : (
                          PERMISSION_SYMBOL[row[m.key]]
                        )}
                      </TableCell>
                    ))}
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </div>

        {/* RBAC matrix (mobile) */}
        <div className="space-y-3 md:hidden">
          <h3 className="text-sm font-medium text-foreground">Role-Based Access (RBAC)</h3>
          {loading ? (
            Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-16 animate-pulse rounded-md border border-border bg-card" />
            ))
          ) : (
            rbacMatrix.map((row) => (
              <div key={row.role} className="rounded-md border border-border bg-card p-4">
                <p className="text-sm font-medium text-foreground">{formatRole(row.role)}</p>
                <div className="mt-1 flex flex-wrap gap-x-4 gap-y-1 text-xs text-muted-foreground">
                  {MODULES.map((m) => (
                    <span key={m.key}>
                      {m.label}: {PERMISSION_SYMBOL[row[m.key]]}
                    </span>
                  ))}
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
