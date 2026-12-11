"use client";

import { useCallback, useEffect, useState } from "react";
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
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { formatRole, toBackendRole } from "@/lib/utils";
import type { BackendRole, Company, RbacMatrixRow, RbacPermission, SessionUser } from "@/lib/types";
import { Copy, Check, Trash2, UserPlus } from "lucide-react";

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

const ROLES: BackendRole[] = [
  "FLEET_MANAGER",
  "DISPATCHER",
  "SAFETY_OFFICER",
  "FINANCIAL_ANALYST",
];

export default function SettingsPage() {
  const { user, refreshUser } = useAuth();
  const isFleetManager = user ? toBackendRole(user.role) === "FLEET_MANAGER" : false;

  const [company, setCompany] = useState<Company | null>(null);
  const [companyUsers, setCompanyUsers] = useState<SessionUser[]>([]);
  const [copiedCode, setCopiedCode] = useState(false);

  const [settings, setSettings] = useState<GeneralSettings | null>(null);
  const [rbacMatrix, setRbacMatrix] = useState<RbacMatrixRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [savingCompany, setSavingCompany] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  const [savingRbac, setSavingRbac] = useState(false);

  // Add user dialog
  const [addUserOpen, setAddUserOpen] = useState(false);
  const [newUserName, setNewUserName] = useState("");
  const [newUserEmail, setNewUserEmail] = useState("");
  const [newUserPassword, setNewUserPassword] = useState("");
  const [newUserRole, setNewUserRole] = useState<BackendRole>("DISPATCHER");
  const [addingUser, setAddingUser] = useState(false);
  const [addUserError, setAddUserError] = useState<string | null>(null);

  const loadData = useCallback(() => {
    Promise.all([
      apiFetch<GeneralSettings>(API_ENDPOINTS.settings.general),
      apiFetch<RbacMatrixRow[]>(API_ENDPOINTS.settings.rbacMatrix),
      apiFetch<Company>(API_ENDPOINTS.company.profile),
      isFleetManager
        ? apiFetch<SessionUser[]>(API_ENDPOINTS.company.users)
        : Promise.resolve([] as SessionUser[]),
    ])
      .then(([s, matrix, comp, users]) => {
        setSettings(s);
        setRbacMatrix(matrix);
        setCompany(comp);
        setCompanyUsers(users);
      })
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load settings"))
      .finally(() => setLoading(false));
  }, [isFleetManager]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  async function handleCopyCode() {
    if (!company?.companyCode) return;
    await navigator.clipboard?.writeText(company.companyCode).catch(() => {});
    setCopiedCode(true);
    setTimeout(() => setCopiedCode(false), 1800);
  }

  async function handleSaveCompany(e: React.FormEvent) {
    e.preventDefault();
    if (!company) return;
    setSaveError(null);
    setSaveMessage(null);
    setSavingCompany(true);
    try {
      const updated = await apiFetch<Company>(API_ENDPOINTS.company.profile, {
        method: "PATCH",
        body: JSON.stringify({
          name: company.name,
          contactEmail: company.contactEmail,
        }),
      });
      setCompany(updated);
      await refreshUser();
      setSaveMessage("Company profile updated");
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : "Could not update company");
    } finally {
      setSavingCompany(false);
    }
  }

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

  async function handleCreateUser(e: React.FormEvent) {
    e.preventDefault();
    setAddUserError(null);
    setAddingUser(true);
    try {
      await apiFetch<SessionUser>(API_ENDPOINTS.company.users, {
        method: "POST",
        body: JSON.stringify({
          name: newUserName,
          email: newUserEmail,
          password: newUserPassword,
          role: newUserRole,
        }),
      });
      setNewUserName("");
      setNewUserEmail("");
      setNewUserPassword("");
      setNewUserRole("DISPATCHER");
      setAddUserOpen(false);
      loadData();
    } catch (err) {
      setAddUserError(err instanceof Error ? err.message : "Could not create user");
    } finally {
      setAddingUser(false);
    }
  }

  async function handleChangeUserRole(userId: number | string, role: BackendRole) {
    setSaveError(null);
    try {
      await apiFetch(API_ENDPOINTS.company.userRole(userId), {
        method: "PATCH",
        body: JSON.stringify({ role }),
      });
      loadData();
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : "Could not update user role");
    }
  }

  async function handleDeleteUser(userId: number | string) {
    setSaveError(null);
    try {
      await apiFetch(API_ENDPOINTS.company.userById(userId), { method: "DELETE" });
      loadData();
    } catch (err) {
      setSaveError(err instanceof Error ? err.message : "Could not remove user");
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
        {saveError && (
          <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
            {saveError}
          </div>
        )}
        {saveMessage && (
          <div className="rounded-md border border-green-500/30 bg-green-500/10 p-3 text-sm text-green-500">
            {saveMessage}
          </div>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          {/* Company Profile */}
          <div className="rounded-md border border-border bg-card p-4">
            <h3 className="mb-4 text-sm font-medium text-foreground">Company Workspace</h3>
            {loading || !company ? (
              <div className="h-24 animate-pulse rounded-md bg-muted" />
            ) : (
              <form onSubmit={handleSaveCompany} className="space-y-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Company Code (for team invite)</label>
                  <div className="flex items-center gap-2">
                    <Input readOnly value={company.companyCode} className="font-mono text-xs" />
                    <Button type="button" variant="outline" size="sm" onClick={handleCopyCode}>
                      {copiedCode ? <Check className="h-4 w-4 text-green-500" /> : <Copy className="h-4 w-4" />}
                    </Button>
                  </div>
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Company Name</label>
                  <Input
                    disabled={!isFleetManager}
                    value={company.name}
                    onChange={(e) => setCompany({ ...company, name: e.target.value })}
                  />
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Contact Email</label>
                  <Input
                    type="email"
                    disabled={!isFleetManager}
                    value={company.contactEmail ?? ""}
                    onChange={(e) => setCompany({ ...company, contactEmail: e.target.value })}
                  />
                </div>
                {isFleetManager && (
                  <Button type="submit" disabled={savingCompany}>
                    {savingCompany ? "Saving…" : "Update Company"}
                  </Button>
                )}
              </form>
            )}
          </div>

          {/* General settings */}
          <div className="rounded-md border border-border bg-card p-4">
            <h3 className="mb-4 text-sm font-medium text-foreground">General</h3>
            {loading || !settings ? (
              <div className="h-24 animate-pulse rounded-md bg-muted" />
            ) : (
              <form onSubmit={handleSave} className="space-y-3">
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
        </div>

        {/* Team Users Management (Admin / Fleet Manager only) */}
        {isFleetManager && (
          <div className="rounded-md border border-border bg-card">
            <div className="flex items-center justify-between border-b border-border px-4 py-3">
              <div>
                <h3 className="text-sm font-medium text-foreground">Company Team &amp; Users</h3>
                <p className="text-xs text-muted-foreground">
                  Create users and assign RBAC roles within your company workspace
                </p>
              </div>
              <Dialog open={addUserOpen} onOpenChange={setAddUserOpen}>
                <DialogTrigger render={<Button size="sm" />}>
                  <UserPlus className="mr-1.5 h-4 w-4" />
                  Add User
                </DialogTrigger>
                <DialogContent>
                  <DialogHeader>
                    <DialogTitle>Add Company User</DialogTitle>
                  </DialogHeader>
                  <form onSubmit={handleCreateUser} className="space-y-3">
                    {addUserError && (
                      <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                        {addUserError}
                      </div>
                    )}
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Name</label>
                      <Input
                        required
                        placeholder="Full name"
                        value={newUserName}
                        onChange={(e) => setNewUserName(e.target.value)}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Email</label>
                      <Input
                        required
                        type="email"
                        placeholder="user@company.com"
                        value={newUserEmail}
                        onChange={(e) => setNewUserEmail(e.target.value)}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Temporary Password</label>
                      <Input
                        required
                        type="password"
                        minLength={6}
                        placeholder="Min 6 characters"
                        value={newUserPassword}
                        onChange={(e) => setNewUserPassword(e.target.value)}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs text-muted-foreground">Role</label>
                      <Select
                        value={newUserRole}
                        onValueChange={(v) => setNewUserRole((v ?? "DISPATCHER") as BackendRole)}
                      >
                        <SelectTrigger className="w-full">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {ROLES.map((r) => (
                            <SelectItem key={r} value={r}>
                              {formatRole(r)}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                    <Button type="submit" className="w-full" disabled={addingUser}>
                      {addingUser ? "Adding..." : "Create User"}
                    </Button>
                  </form>
                </DialogContent>
              </Dialog>
            </div>

            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Name</TableHead>
                  <TableHead>Email</TableHead>
                  <TableHead>Role</TableHead>
                  <TableHead>Action</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {companyUsers.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={4} className="text-center text-muted-foreground">
                      No users found
                    </TableCell>
                  </TableRow>
                ) : (
                  companyUsers.map((member) => {
                    const isSelf = member.email === user?.email;
                    return (
                      <TableRow key={member.email}>
                        <TableCell className="font-medium text-foreground">
                          {member.name} {isSelf ? "(You)" : ""}
                        </TableCell>
                        <TableCell>{member.email}</TableCell>
                        <TableCell>
                          <Select
                            disabled={isSelf}
                            value={toBackendRole(member.role)}
                            onValueChange={(v) =>
                              member.id != null &&
                              handleChangeUserRole(member.id, (v ?? "DISPATCHER") as BackendRole)
                            }
                          >
                            <SelectTrigger className="w-44">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              {ROLES.map((r) => (
                                <SelectItem key={r} value={r}>
                                  {formatRole(r)}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </TableCell>
                        <TableCell>
                          {!isSelf && member.id != null ? (
                            <Button
                              size="sm"
                              variant="ghost"
                              onClick={() => handleDeleteUser(member.id!)}
                              title="Remove user"
                            >
                              <Trash2 className="h-4 w-4 text-red-500" />
                            </Button>
                          ) : (
                            <span className="text-xs text-muted-foreground">—</span>
                          )}
                        </TableCell>
                      </TableRow>
                    );
                  })
                )}
              </TableBody>
            </Table>
          </div>
        )}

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
