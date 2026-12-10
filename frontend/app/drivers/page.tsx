"use client";

import { useCallback, useEffect, useState } from "react";
import { TopBar } from "@/components/topbar";
import { StatusBadge } from "@/components/status-badge";
import { LoadingSpinner } from "@/components/LoadingSpinner";
import { Pagination } from "@/components/Pagination";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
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
} from "@/components/ui/dialog";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { toBackendRole } from "@/lib/utils";
import type {
  Driver,
  DriverStatusSummary,
  LicenseCategory,
  PagedResponse,
} from "@/lib/types";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { driverSchema } from "@/lib/validations";
import type { z } from "zod";
import { ArrowUp, ArrowDown, Bell, Pencil, Trash2, Upload } from "lucide-react";

type DriverForm = z.infer<typeof driverSchema>;

const emptyForm: DriverForm = {
  name: "",
  licenseNo: "",
  category: "LMV",
  expiry: "",
  contact: "",
  safetyScore: "100",
  status: "AVAILABLE",
};

const CATEGORIES: LicenseCategory[] = ["LMV", "LMV_TR", "TRANS", "HMV", "HGMV", "MGV"];

const STATUS_BADGES = [
  { key: "available" as const, label: "Available" },
  { key: "on_trip" as const, label: "On Trip" },
  { key: "off_duty" as const, label: "Off Duty" },
  { key: "suspended" as const, label: "Suspended" },
];

export default function DriversPage() {
  const { user } = useAuth();
  const roleKey = user ? toBackendRole(user.role) : null;
  const canEdit = roleKey === "FLEET_MANAGER" || roleKey === "SAFETY_OFFICER";

  const [drivers, setDrivers] = useState<Driver[]>([]);
  const [totalPages, setTotalPages] = useState(1);
  const [summary, setSummary] = useState<DriverStatusSummary | null>(null);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingDriver, setEditingDriver] = useState<Driver | null>(null);
  const [sortBy, setSortBy] = useState("id");
  const [sortOrder, setSortOrder] = useState<"asc" | "desc">("asc");
  const [page, setPage] = useState(1);
  const pageSize = 10;

  const {
    register,
    handleSubmit,
    reset,
    setValue,
    watch,
    formState: { errors, isSubmitting },
    setError: setFormError,
  } = useForm<DriverForm>({
    resolver: zodResolver(driverSchema),
    defaultValues: emptyForm,
  });

  const fetchDrivers = useCallback(() => {
    setLoading(true);
    setError(null);
    Promise.all([
      apiFetch<PagedResponse<Driver>>(API_ENDPOINTS.drivers.list, {
        params: {
          search: search || undefined,
          page: page - 1,
          size: pageSize,
          sort: `${sortBy},${sortOrder}`,
        },
      }),
      apiFetch<DriverStatusSummary>(API_ENDPOINTS.drivers.statusSummary).catch(() => null),
    ])
      .then(([res, sum]) => {
        setDrivers(res.content ?? []);
        setTotalPages(Math.max(1, res.page?.totalPages ?? 1));
        if (sum) setSummary(sum);
      })
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load drivers"))
      .finally(() => setLoading(false));
  }, [search, sortBy, sortOrder, page]);

  useEffect(() => {
    fetchDrivers();
  }, [fetchDrivers]);

  function handleSort(column: string) {
    if (sortBy === column) {
      setSortOrder((prev) => (prev === "asc" ? "desc" : "asc"));
    } else {
      setSortBy(column);
      setSortOrder("asc");
    }
    setPage(1);
  }

  function SortIcon({ column }: { column: string }) {
    if (sortBy !== column) return null;
    return sortOrder === "asc" ? (
      <ArrowUp className="inline h-3 w-3" />
    ) : (
      <ArrowDown className="inline h-3 w-3" />
    );
  }

  function openCreateDialog() {
    setEditingDriver(null);
    reset(emptyForm);
    setDialogOpen(true);
  }

  function openEditDialog(d: Driver) {
    setEditingDriver(d);
    reset({
      name: d.name,
      licenseNo: d.licenseNo,
      category: d.category,
      expiry: d.expiry,
      contact: String(d.contact),
      safetyScore: String(d.safetyScore),
      status: d.status,
    });
    setDialogOpen(true);
  }

  async function onSubmitDriver(data: DriverForm) {
    try {
      const body = {
        name: data.name.trim(),
        licenseNo: data.licenseNo.trim().toUpperCase(),
        category: data.category,
        expiry: data.expiry,
        contact: Number(data.contact),
        safetyScore: Number(data.safetyScore),
        status: data.status || "AVAILABLE",
      };
      if (editingDriver) {
        await apiFetch(API_ENDPOINTS.drivers.byId(editingDriver.id), {
          method: "PUT",
          body: JSON.stringify(body),
        });
      } else {
        await apiFetch(API_ENDPOINTS.drivers.list, {
          method: "POST",
          body: JSON.stringify(body),
        });
      }
      reset(emptyForm);
      setEditingDriver(null);
      setDialogOpen(false);
      fetchDrivers();
    } catch (err) {
      setFormError("root", {
        message: err instanceof Error ? err.message : "Could not save driver",
      });
    }
  }

  async function handleDelete(id: number) {
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.drivers.byId(id), { method: "DELETE" });
      fetchDrivers();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not delete driver");
    }
  }

  async function handleCsvImport(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setError(null);
    const formData = new FormData();
    formData.append("file", file);
    try {
      await apiFetch(API_ENDPOINTS.drivers.addCsv, { method: "POST", body: formData });
      fetchDrivers();
    } catch (err) {
      setError(err instanceof Error ? err.message : "CSV import failed");
    }
  }

  async function handleSendReminders() {
    setNotice(null);
    setError(null);
    try {
      const res = await apiFetch<{ expiringDrivers: number; emailSent: boolean; message: string }>(
        API_ENDPOINTS.drivers.licenseReminders,
        { method: "POST" }
      );
      setNotice(`${res.message} (${res.expiringDrivers} expiring soon)`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not check reminders");
    }
  }

  return (
    <div>
      <TopBar
        onSearch={(q) => {
          setPage(1);
          setSearch(q);
        }}
        searchPlaceholder="Search drivers..."
      />

      <div className="p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-end gap-2">
          {canEdit && (
            <>
              <Button variant="outline" onClick={handleSendReminders}>
                <Bell className="mr-1.5 h-4 w-4" />
                License Reminders
              </Button>
              <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-md border border-border bg-card px-3 py-1.5 text-sm font-medium text-foreground hover:bg-muted">
                <Upload className="h-4 w-4" />
                Import CSV
                <input type="file" accept=".csv" className="hidden" onChange={handleCsvImport} />
              </label>
              <Button onClick={openCreateDialog}>+ Add Driver</Button>
            </>
          )}
        </div>

        {notice && (
          <div className="rounded-md border border-orange-500/30 bg-orange-500/10 p-3 text-sm text-orange-500">
            {notice}
          </div>
        )}

        <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
          <DialogContent>
            <DialogHeader>
              <DialogTitle>{editingDriver ? "Edit Driver" : "Add Driver"}</DialogTitle>
            </DialogHeader>
            <form onSubmit={handleSubmit(onSubmitDriver)} className="space-y-3">
              {errors.root && (
                <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                  {errors.root.message}
                </div>
              )}
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Full Name</label>
                <Input placeholder="Ravi Kumar" {...register("name")} />
                {errors.name && <p className="text-xs text-red-500">{errors.name.message}</p>}
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">
                  License No. (e.g. KA0120231234567)
                </label>
                <Input placeholder="KA0120231234567" {...register("licenseNo")} />
                {errors.licenseNo && (
                  <p className="text-xs text-red-500">{errors.licenseNo.message}</p>
                )}
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Category</label>
                  <Select
                    value={watch("category")}
                    onValueChange={(v) => setValue("category", v ?? "LMV")}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue placeholder="Category" />
                    </SelectTrigger>
                    <SelectContent>
                      {CATEGORIES.map((c) => (
                        <SelectItem key={c} value={c}>{c}</SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  {errors.category && (
                    <p className="text-xs text-red-500">{errors.category.message}</p>
                  )}
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">License Expiry</label>
                  <Input type="date" {...register("expiry")} />
                  {errors.expiry && <p className="text-xs text-red-500">{errors.expiry.message}</p>}
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">10-Digit Contact</label>
                  <Input placeholder="9876543210" {...register("contact")} />
                  {errors.contact && (
                    <p className="text-xs text-red-500">{errors.contact.message}</p>
                  )}
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Safety Score (0-100)</label>
                  <Input type="number" min={0} max={100} {...register("safetyScore")} />
                  {errors.safetyScore && (
                    <p className="text-xs text-red-500">{errors.safetyScore.message}</p>
                  )}
                </div>
              </div>
              {editingDriver && (
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Status</label>
                  <Select
                    value={watch("status") ?? "AVAILABLE"}
                    onValueChange={(v) => setValue("status", v ?? "AVAILABLE")}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="AVAILABLE">Available</SelectItem>
                      <SelectItem value="OFF_DUTY">Off Duty</SelectItem>
                      <SelectItem value="SUSPENDED">Suspended</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              )}
              <Button type="submit" className="w-full" disabled={isSubmitting}>
                {isSubmitting ? "Saving..." : editingDriver ? "Save Driver" : "Add Driver"}
              </Button>
            </form>
          </DialogContent>
        </Dialog>

        {error && (
          <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
            {error}
          </div>
        )}

        {/* Desktop table */}
        <div className="hidden rounded-md border border-border bg-card md:block">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleSort("name")}
                  onKeyDown={(e) => e.key === "Enter" && handleSort("name")}
                >
                  Driver <SortIcon column="name" />
                </TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleSort("licenseNo")}
                  onKeyDown={(e) => e.key === "Enter" && handleSort("licenseNo")}
                >
                  License No. <SortIcon column="licenseNo" />
                </TableHead>
                <TableHead>Category</TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleSort("expiry")}
                  onKeyDown={(e) => e.key === "Enter" && handleSort("expiry")}
                >
                  Expiry <SortIcon column="expiry" />
                </TableHead>
                <TableHead>Contact</TableHead>
                <TableHead>Trip Compl.</TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleSort("safetyScore")}
                  onKeyDown={(e) => e.key === "Enter" && handleSort("safetyScore")}
                >
                  Safety <SortIcon column="safetyScore" />
                </TableHead>
                <TableHead
                  className="cursor-pointer select-none"
                  role="button"
                  tabIndex={0}
                  onClick={() => handleSort("status")}
                  onKeyDown={(e) => e.key === "Enter" && handleSort("status")}
                >
                  Status <SortIcon column="status" />
                </TableHead>
                {canEdit && <TableHead>Actions</TableHead>}
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={canEdit ? 9 : 8}>
                    <LoadingSpinner />
                  </TableCell>
                </TableRow>
              ) : drivers.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={canEdit ? 9 : 8} className="text-center text-muted-foreground">
                    No drivers found
                  </TableCell>
                </TableRow>
              ) : (
                drivers.map((d) => (
                  <TableRow key={d.id}>
                    <TableCell>{d.name}</TableCell>
                    <TableCell className="font-mono text-xs">{d.licenseNo}</TableCell>
                    <TableCell>{d.category}</TableCell>
                    <TableCell>{d.expiry}</TableCell>
                    <TableCell>{d.contact}</TableCell>
                    <TableCell>{d.tripCompletionPct ?? 100}%</TableCell>
                    <TableCell>{d.safetyScore}%</TableCell>
                    <TableCell>
                      <StatusBadge status={d.status} />
                    </TableCell>
                    {canEdit && (
                      <TableCell>
                        <div className="flex items-center gap-1">
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => openEditDialog(d)}
                            title="Edit"
                          >
                            <Pencil className="h-4 w-4" />
                          </Button>
                          {d.status !== "ON_TRIP" && (
                            <Button
                              size="sm"
                              variant="ghost"
                              onClick={() => handleDelete(d.id)}
                              title="Delete"
                            >
                              <Trash2 className="h-4 w-4 text-red-500" />
                            </Button>
                          )}
                        </div>
                      </TableCell>
                    )}
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </div>

        {/* Mobile cards */}
        <div className="space-y-3 md:hidden">
          {loading ? (
            Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-24 animate-pulse rounded-md border border-border bg-card" />
            ))
          ) : drivers.length === 0 ? (
            <p className="py-8 text-center text-sm text-muted-foreground">No drivers found</p>
          ) : (
            drivers.map((d) => (
              <div key={d.id} className="rounded-md border border-border bg-card p-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-foreground">{d.name}</span>
                  <StatusBadge status={d.status} />
                </div>
                <div className="mt-1 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-muted-foreground">
                  <span className="font-mono">{d.licenseNo}</span>
                  <span>{d.category}</span>
                </div>
                <div className="mt-0.5 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-muted-foreground">
                  <span>Exp: {d.expiry}</span>
                  <span>{d.contact}</span>
                </div>
                <div className="mt-0.5 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-muted-foreground">
                  <span>Safety: {d.safetyScore}%</span>
                  <span>Trips: {d.tripCompletionPct ?? 100}%</span>
                </div>
              </div>
            ))
          )}
        </div>

        {/* Status totals strip */}
        {summary && (
          <div className="flex flex-wrap items-center gap-2">
            {STATUS_BADGES.map(({ key, label }) => (
              <div
                key={key}
                className="flex items-center gap-1.5 rounded-md border border-border bg-card px-3 py-1.5"
              >
                <StatusBadge status={label} />
                <span className="text-sm text-foreground">{summary[key]}</span>
              </div>
            ))}
          </div>
        )}

        <Pagination
          currentPage={page}
          totalPages={totalPages}
          onPageChange={setPage}
        />

        <p className="text-xs text-muted-foreground">
          Rule: expired license or suspended status blocks trip assignment.
        </p>
      </div>
    </div>
  );
}
