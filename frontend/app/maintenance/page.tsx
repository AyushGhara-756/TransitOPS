"use client";

import { useCallback, useEffect, useState } from "react";
import { TopBar } from "@/components/topbar";
import { StatusBadge } from "@/components/status-badge";
import { LoadingSpinner } from "@/components/LoadingSpinner";
import { Pagination } from "@/components/Pagination";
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
} from "@/components/ui/dialog";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { formatEnumLabel, toBackendRole } from "@/lib/utils";
import type { MaintenanceRecord, PagedResponse, Vehicle } from "@/lib/types";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { maintenanceSchema } from "@/lib/validations";
import { Trash2 } from "lucide-react";

interface MaintenanceForm {
  vehicleId: string;
  serviceType: string;
  description: string;
  cost: string;
  scheduledDate: string;
  status: string;
}

const DEFAULT_SERVICE_TYPES = [
  "OIL_CHANGE",
  "TYRE_ROTATION",
  "BRAKE_SERVICE",
  "ENGINE_SERVICE",
  "GENERAL_INSPECTION",
  "OTHER",
];

const emptyForm: MaintenanceForm = {
  vehicleId: "",
  serviceType: "OIL_CHANGE",
  description: "",
  cost: "0",
  scheduledDate: "",
  status: "IN_SHOP",
};

export default function MaintenancePage() {
  const { user } = useAuth();
  const roleKey = user ? toBackendRole(user.role) : null;
  const canEdit = roleKey === "FLEET_MANAGER" || roleKey === "DISPATCHER";

  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [records, setRecords] = useState<MaintenanceRecord[]>([]);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [serviceTypes, setServiceTypes] = useState<string[]>(DEFAULT_SERVICE_TYPES);
  const [page, setPage] = useState(1);
  const [showForm, setShowForm] = useState(false);
  const pageSize = 10;

  // Close maintenance dialog
  const [closingRecord, setClosingRecord] = useState<MaintenanceRecord | null>(null);
  const [closingCost, setClosingCost] = useState("");
  const [closing, setClosing] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    setValue,
    watch,
    formState: { errors, isSubmitting },
    setError: setFormError,
  } = useForm<MaintenanceForm>({
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    resolver: zodResolver(maintenanceSchema) as any,
    defaultValues: emptyForm,
  });

  const fetchRecords = useCallback(() => {
    setLoading(true);
    setError(null);
    apiFetch<MaintenanceRecord[]>(API_ENDPOINTS.maintenance.list, {
      params: { search: search || undefined },
    })
      .then(setRecords)
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load maintenance log"))
      .finally(() => setLoading(false));
  }, [search]);

  useEffect(() => {
    fetchRecords();
  }, [fetchRecords]);

  useEffect(() => {
    apiFetch<PagedResponse<Vehicle>>(API_ENDPOINTS.vehicles.list, { params: { size: 100 } })
      .then((res) => setVehicles(res.content ?? []))
      .catch(() => {});
    apiFetch<string[]>(API_ENDPOINTS.maintenance.serviceTypes)
      .then((types) => setServiceTypes(types.length ? types : DEFAULT_SERVICE_TYPES))
      .catch(() => setServiceTypes(DEFAULT_SERVICE_TYPES));
  }, []);

  async function onSave(data: MaintenanceForm) {
    try {
      await apiFetch(API_ENDPOINTS.maintenance.list, {
        method: "POST",
        body: JSON.stringify({
          vehicleId: Number(data.vehicleId),
          serviceType: data.serviceType,
          description: data.description?.trim() || undefined,
          cost: Number(data.cost),
          scheduledDate: data.scheduledDate || undefined,
          status: data.status,
        }),
      });
      reset(emptyForm);
      fetchRecords();
    } catch (err) {
      setFormError("root", {
        message: err instanceof Error ? err.message : "Could not save service record",
      });
    }
  }

  function openCloseDialog(record: MaintenanceRecord) {
    setClosingRecord(record);
    setClosingCost(String(record.cost ?? 0));
  }

  async function handleConfirmClose(e: React.FormEvent) {
    e.preventDefault();
    if (!closingRecord) return;
    setClosing(true);
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.maintenance.close(closingRecord.id), {
        method: "PATCH",
        body: JSON.stringify({
          cost: closingCost !== "" ? Number(closingCost) : undefined,
        }),
      });
      setClosingRecord(null);
      fetchRecords();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not close maintenance");
    } finally {
      setClosing(false);
    }
  }

  async function handleDelete(id: number) {
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.maintenance.byId(id), { method: "DELETE" });
      fetchRecords();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not delete maintenance record");
    }
  }

  return (
    <div>
      <TopBar
        onSearch={(q) => {
          setPage(1);
          setSearch(q);
        }}
        searchPlaceholder="Search maintenance..."
      />

      <div className="p-6 grid gap-6 lg:grid-cols-2">
        {/* Log service record form */}
        <div className="rounded-md border border-border bg-card p-4">
          <button
            onClick={() => setShowForm((prev) => !prev)}
            className="mb-4 flex w-full items-center justify-between text-sm font-medium text-foreground md:cursor-default md:pointer-events-none"
          >
            <span>Log Service Record</span>
            <span className="text-xs text-muted-foreground md:hidden">
              {showForm ? "Hide" : "Show"}
            </span>
          </button>
          <div className={showForm ? "block" : "hidden md:block"}>
            <form onSubmit={handleSubmit(onSave)} className="space-y-3">
              {errors.root && (
                <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                  {errors.root.message}
                </div>
              )}

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Vehicle</label>
                <Select
                  value={watch("vehicleId")}
                  onValueChange={(v) => setValue("vehicleId", v ?? "")}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder="Select vehicle" />
                  </SelectTrigger>
                  <SelectContent>
                    {vehicles.map((v) => (
                      <SelectItem key={v.id} value={String(v.id)}>
                        {v.regId} · {v.model}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {errors.vehicleId && (
                  <p className="text-xs text-red-500">{errors.vehicleId.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Service Type</label>
                <Select
                  value={watch("serviceType")}
                  onValueChange={(v) => setValue("serviceType", v ?? "OIL_CHANGE")}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue placeholder="Select service type" />
                  </SelectTrigger>
                  <SelectContent>
                    {serviceTypes.map((st) => (
                      <SelectItem key={st} value={st}>
                        {formatEnumLabel(st)}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {errors.serviceType && (
                  <p className="text-xs text-red-500">{errors.serviceType.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Description (optional)</label>
                <Input placeholder="Routine checkup or issue details" {...register("description")} />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Cost (₹)</label>
                  <Input type="number" step="0.01" {...register("cost")} />
                  {errors.cost && <p className="text-xs text-red-500">{errors.cost.message}</p>}
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Scheduled Date</label>
                  <Input type="date" {...register("scheduledDate")} />
                  {errors.scheduledDate && (
                    <p className="text-xs text-red-500">{errors.scheduledDate.message}</p>
                  )}
                </div>
              </div>

              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Status</label>
                <Select
                  value={watch("status")}
                  onValueChange={(v) => setValue("status", v ?? "IN_SHOP")}
                >
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="IN_SHOP">In Shop</SelectItem>
                    <SelectItem value="SCHEDULED">Scheduled</SelectItem>
                  </SelectContent>
                </Select>
                {errors.status && <p className="text-xs text-red-500">{errors.status.message}</p>}
              </div>

              {canEdit && (
                <Button type="submit" className="w-full" disabled={isSubmitting}>
                  {isSubmitting ? "Saving…" : "Save"}
                </Button>
              )}
            </form>
          </div>

          <div className="mt-6 text-xs text-muted-foreground space-y-1">
            <p>Available ⇄ In Shop</p>
            <p>Rule: In Shop vehicles are removed from the dispatch pool.</p>
          </div>
        </div>

        {/* Service log table (desktop) */}
        <div className="hidden rounded-md border border-border bg-card md:block">
          <div className="border-b border-border px-4 py-3">
            <h3 className="text-sm font-medium text-foreground">Service Log</h3>
          </div>
          {error && (
            <div className="m-4 rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
              {error}
            </div>
          )}
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Vehicle</TableHead>
                <TableHead>Service</TableHead>
                <TableHead>Cost</TableHead>
                <TableHead>Status</TableHead>
                <TableHead>Action</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={5}>
                    <LoadingSpinner />
                  </TableCell>
                </TableRow>
              ) : records.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={5} className="text-center text-muted-foreground">
                    No service records
                  </TableCell>
                </TableRow>
              ) : (
                records.slice((page - 1) * pageSize, page * pageSize).map((r) => (
                  <TableRow key={r.id}>
                    <TableCell>{r.vehicleName}</TableCell>
                    <TableCell>{formatEnumLabel(r.serviceType)}</TableCell>
                    <TableCell>₹{Number(r.cost).toLocaleString()}</TableCell>
                    <TableCell>
                      <StatusBadge status={r.status} />
                    </TableCell>
                    <TableCell>
                      <div className="flex items-center gap-1">
                        {canEdit && (r.status === "IN_SHOP" || r.status === "SCHEDULED") ? (
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => openCloseDialog(r)}
                          >
                            Close
                          </Button>
                        ) : (
                          <span className="text-xs text-muted-foreground">—</span>
                        )}
                        {canEdit && (
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => handleDelete(r.id)}
                            title="Delete"
                          >
                            <Trash2 className="h-4 w-4 text-red-500" />
                          </Button>
                        )}
                      </div>
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>

          <Pagination
            currentPage={page}
            totalPages={Math.max(1, Math.ceil(records.length / pageSize))}
            onPageChange={setPage}
          />
        </div>

        {/* Mobile cards */}
        <div className="space-y-3 md:hidden">
          <h3 className="text-sm font-medium text-foreground">Service Log</h3>
          {error && (
            <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-sm text-red-500">
              {error}
            </div>
          )}
          {loading ? (
            Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-20 animate-pulse rounded-md border border-border bg-card" />
            ))
          ) : records.length === 0 ? (
            <p className="py-8 text-center text-sm text-muted-foreground">No service records</p>
          ) : (
            records.slice((page - 1) * pageSize, page * pageSize).map((r) => (
              <div key={r.id} className="rounded-md border border-border bg-card p-4">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-foreground">{r.vehicleName}</span>
                  <StatusBadge status={r.status} />
                </div>
                <p className="mt-1 text-xs text-muted-foreground">
                  {formatEnumLabel(r.serviceType)}
                </p>
                <div className="mt-1 flex items-center justify-between">
                  <span className="text-xs text-muted-foreground">
                    ₹{Number(r.cost).toLocaleString()}
                  </span>
                  {canEdit && (r.status === "IN_SHOP" || r.status === "SCHEDULED") && (
                    <Button size="sm" variant="outline" onClick={() => openCloseDialog(r)}>
                      Close
                    </Button>
                  )}
                </div>
              </div>
            ))
          )}
          <Pagination
            currentPage={page}
            totalPages={Math.max(1, Math.ceil(records.length / pageSize))}
            onPageChange={setPage}
          />
        </div>

        <Dialog open={!!closingRecord} onOpenChange={(open) => !open && setClosingRecord(null)}>
          <DialogContent>
            <DialogHeader>
              <DialogTitle>Close Maintenance Record</DialogTitle>
            </DialogHeader>
            <form onSubmit={handleConfirmClose} className="space-y-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Final Cost (₹)</label>
                <Input
                  type="number"
                  step="0.01"
                  value={closingCost}
                  onChange={(e) => setClosingCost(e.target.value)}
                />
              </div>
              <Button type="submit" className="w-full" disabled={closing}>
                {closing ? "Closing..." : "Complete & Restore Vehicle"}
              </Button>
            </form>
          </DialogContent>
        </Dialog>
      </div>
    </div>
  );
}
