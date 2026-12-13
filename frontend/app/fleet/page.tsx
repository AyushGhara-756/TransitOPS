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
import { API_ENDPOINTS, apiDownload, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { toBackendRole } from "@/lib/utils";
import type { PagedResponse, Vehicle, VehicleCost, VehicleDocument } from "@/lib/types";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { vehicleSchema } from "@/lib/validations";
import { TrackingMapModal } from "@/components/tracking-map-modal";
import { FileText, MapPin, Pencil, Trash2, Ban, Upload, Download } from "lucide-react";

interface VehicleForm {
  regId: string;
  model: string;
  type: string;
  maxLoad: string;
  odometer: string;
  acquisitionCost: string;
  region: string;
}

const emptyForm: VehicleForm = {
  regId: "",
  model: "",
  type: "",
  maxLoad: "",
  odometer: "",
  acquisitionCost: "",
  region: "",
};

const VEHICLE_TYPES = ["LCV", "HCV", "Van", "Truck", "Mini"];
const VEHICLE_STATUSES = [
  { value: "AVAILABLE", label: "Available" },
  { value: "ON_TRIP", label: "On Trip" },
  { value: "IN_SHOP", label: "In Shop" },
  { value: "RETIRED", label: "Retired" },
];

export default function FleetPage() {
  const { user } = useAuth();
  const canEdit = user ? toBackendRole(user.role) === "FLEET_MANAGER" : false;

  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [totalPages, setTotalPages] = useState(1);
  const [search, setSearch] = useState("");
  const [type, setType] = useState("");
  const [status, setStatus] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [vehicleTypes, setVehicleTypes] = useState<string[]>([]);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingVehicle, setEditingVehicle] = useState<Vehicle | null>(null);
  const [page, setPage] = useState(1);
  const pageSize = 10;

  // Vehicle documents & costs modal state
  const [docsVehicle, setDocsVehicle] = useState<Vehicle | null>(null);
  const [documents, setDocuments] = useState<VehicleDocument[]>([]);
  const [vehicleCost, setVehicleCost] = useState<VehicleCost | null>(null);
  const [docsLoading, setDocsLoading] = useState(false);
  const [docsError, setDocsError] = useState<string | null>(null);

  // Live tracking map modal (only opens on View Map click)
  const [mapVehicle, setMapVehicle] = useState<Vehicle | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
    setError: setFormError,
  } = useForm<VehicleForm>({
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    resolver: zodResolver(vehicleSchema) as any,
    defaultValues: emptyForm,
  });

  const loadVehicles = useCallback(() => {
    setLoading(true);
    setError(null);
    apiFetch<PagedResponse<Vehicle>>(API_ENDPOINTS.vehicles.list, {
      params: {
        search: search || undefined,
        type: type || undefined,
        status: status || undefined,
        page: page - 1,
        size: pageSize,
      },
    })
      .then((res) => {
        setVehicles(res.content ?? []);
        setTotalPages(Math.max(1, res.page?.totalPages ?? 1));
      })
      .catch((err) => setError(err instanceof Error ? err.message : "Failed to load vehicles"))
      .finally(() => setLoading(false));
  }, [search, type, status, page]);

  useEffect(() => {
    let cancelled = false;
    apiFetch<PagedResponse<Vehicle>>(API_ENDPOINTS.vehicles.list, {
      params: {
        search: search || undefined,
        type: type || undefined,
        status: status || undefined,
        page: page - 1,
        size: pageSize,
      },
    })
      .then((res) => {
        if (cancelled) return;
        setError(null);
        setVehicles(res.content ?? []);
        setTotalPages(Math.max(1, res.page?.totalPages ?? 1));
      })
      .catch((err) => {
        if (!cancelled) setError(err instanceof Error ? err.message : "Failed to load vehicles");
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [search, type, status, page]);

  useEffect(() => {
    apiFetch<string[]>(API_ENDPOINTS.vehicles.types)
      .then((types) => setVehicleTypes(types.length ? types : VEHICLE_TYPES))
      .catch(() => setVehicleTypes(VEHICLE_TYPES));
  }, []);

  function openCreateDialog() {
    setEditingVehicle(null);
    reset(emptyForm);
    setDialogOpen(true);
  }

  function openEditDialog(v: Vehicle) {
    setEditingVehicle(v);
    reset({
      regId: v.regId,
      model: v.model,
      type: v.type,
      maxLoad: String(v.maxLoad),
      odometer: String(v.odometer),
      acquisitionCost: String(v.acquisitionCost),
      region: v.region ?? "",
    });
    setDialogOpen(true);
  }

  async function onSubmitVehicle(data: VehicleForm) {
    try {
      const body = {
        regId: data.regId.trim().toUpperCase(),
        model: data.model.trim(),
        type: data.type.trim(),
        maxLoad: Number(data.maxLoad),
        odometer: Number(data.odometer),
        acquisitionCost: Number(data.acquisitionCost),
        region: data.region?.trim() || undefined,
      };
      if (editingVehicle) {
        await apiFetch(API_ENDPOINTS.vehicles.byId(editingVehicle.id), {
          method: "PUT",
          body: JSON.stringify(body),
        });
      } else {
        await apiFetch(API_ENDPOINTS.vehicles.list, {
          method: "POST",
          body: JSON.stringify(body),
        });
      }
      reset(emptyForm);
      setEditingVehicle(null);
      setDialogOpen(false);
      loadVehicles();
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Could not save vehicle";
      if (
        msg.includes("409") ||
        msg.toLowerCase().includes("already exists") ||
        msg.toLowerCase().includes("unique")
      ) {
        setFormError("regId", { message: "Registration number already exists" });
      } else {
        setFormError("root", { message: msg });
      }
    }
  }

  async function handleRetire(id: number) {
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.vehicles.retire(id), { method: "POST" });
      loadVehicles();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not retire vehicle");
    }
  }

  async function handleDelete(id: number) {
    setError(null);
    try {
      await apiFetch(API_ENDPOINTS.vehicles.byId(id), { method: "DELETE" });
      loadVehicles();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not delete vehicle");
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
      await apiFetch(API_ENDPOINTS.vehicles.addCsv, {
        method: "POST",
        body: formData,
      });
      loadVehicles();
    } catch (err) {
      setError(err instanceof Error ? err.message : "CSV import failed");
    }
  }

  async function openDetailsDialog(vehicle: Vehicle) {
    setDocsVehicle(vehicle);
    setDocsLoading(true);
    setDocsError(null);
    try {
      const [docs, costs] = await Promise.all([
        apiFetch<VehicleDocument[]>(API_ENDPOINTS.vehicles.documents(vehicle.id)),
        apiFetch<VehicleCost>(API_ENDPOINTS.vehicles.costs(vehicle.id)),
      ]);
      setDocuments(docs);
      setVehicleCost(costs);
    } catch (err) {
      setDocsError(err instanceof Error ? err.message : "Failed to load vehicle details");
    } finally {
      setDocsLoading(false);
    }
  }

  async function handleUploadDocument(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file || !docsVehicle) return;
    setDocsError(null);
    const formData = new FormData();
    formData.append("file", file);
    try {
      const created = await apiFetch<VehicleDocument>(
        API_ENDPOINTS.vehicles.documents(docsVehicle.id),
        { method: "POST", body: formData }
      );
      setDocuments((prev) => [created, ...prev]);
    } catch (err) {
      setDocsError(err instanceof Error ? err.message : "Upload failed");
    }
  }

  async function handleDownloadDocument(doc: VehicleDocument) {
    try {
      const blob = await apiDownload(API_ENDPOINTS.vehicles.downloadDocument(doc.id));
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = doc.fileName;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setDocsError(err instanceof Error ? err.message : "Download failed");
    }
  }

  async function handleDeleteDocument(docId: number) {
    try {
      await apiFetch(API_ENDPOINTS.vehicles.deleteDocument(docId), { method: "DELETE" });
      setDocuments((prev) => prev.filter((d) => d.id !== docId));
    } catch (err) {
      setDocsError(err instanceof Error ? err.message : "Delete failed");
    }
  }

  return (
    <div>
      <TopBar
        onSearch={(q) => {
          setPage(1);
          setSearch(q);
        }}
        searchPlaceholder="Search vehicles..."
      />

      <div className="p-6 space-y-4">
        <div className="flex flex-col items-stretch justify-between gap-3 sm:flex-row sm:items-center">
          <div className="flex flex-col gap-3 sm:flex-row sm:flex-wrap">
            <Select
              value={type}
              onValueChange={(v) => {
                setPage(1);
                setType(v ?? "");
              }}
            >
              <SelectTrigger className="w-full sm:w-36">
                <SelectValue placeholder="Type: All" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="">All</SelectItem>
                {vehicleTypes.map((t) => (
                  <SelectItem key={t} value={t}>{t}</SelectItem>
                ))}
              </SelectContent>
            </Select>

            <Select
              value={status}
              onValueChange={(v) => {
                setPage(1);
                setStatus(v ?? "");
              }}
            >
              <SelectTrigger className="w-full sm:w-36">
                <SelectValue placeholder="Status: All" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="">All</SelectItem>
                {VEHICLE_STATUSES.map((s) => (
                  <SelectItem key={s.value} value={s.value}>{s.label}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          {canEdit && (
            <div className="flex items-center gap-2">
              <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-md border border-border bg-card px-3 py-1.5 text-sm font-medium text-foreground hover:bg-muted">
                <Upload className="h-4 w-4" />
                Import CSV
                <input type="file" accept=".csv" className="hidden" onChange={handleCsvImport} />
              </label>
              <Button onClick={openCreateDialog}>+ Add Vehicle</Button>
            </div>
          )}
        </div>

        <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
          <DialogContent>
            <DialogHeader>
              <DialogTitle>{editingVehicle ? "Edit Vehicle" : "Add Vehicle"}</DialogTitle>
            </DialogHeader>
            <form onSubmit={handleSubmit(onSubmitVehicle)} className="space-y-3">
              {errors.root && (
                <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                  {errors.root.message}
                </div>
              )}
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Registration ID (e.g. KA-01-AB-1234)</label>
                <Input placeholder="KA-01-AB-1234" {...register("regId")} />
                {errors.regId && <p className="text-xs text-red-500">{errors.regId.message}</p>}
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Make / Model</label>
                <Input placeholder="Tata Ace" {...register("model")} />
                {errors.model && <p className="text-xs text-red-500">{errors.model.message}</p>}
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Type</label>
                  <Input placeholder="LCV / HCV / Van" {...register("type")} />
                  {errors.type && <p className="text-xs text-red-500">{errors.type.message}</p>}
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Region</label>
                  <Input placeholder="South / West" {...register("region")} />
                </div>
              </div>
              <div className="grid grid-cols-3 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Capacity (kg)</label>
                  <Input type="number" step="0.01" {...register("maxLoad")} />
                  {errors.maxLoad && <p className="text-xs text-red-500">{errors.maxLoad.message}</p>}
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Odometer</label>
                  <Input type="number" step="0.01" {...register("odometer")} />
                  {errors.odometer && <p className="text-xs text-red-500">{errors.odometer.message}</p>}
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Acq. Cost</label>
                  <Input type="number" step="0.01" {...register("acquisitionCost")} />
                  {errors.acquisitionCost && (
                    <p className="text-xs text-red-500">{errors.acquisitionCost.message}</p>
                  )}
                </div>
              </div>
              <Button type="submit" className="w-full" disabled={isSubmitting}>
                {isSubmitting ? "Saving..." : editingVehicle ? "Save Vehicle" : "Add Vehicle"}
              </Button>
            </form>
          </DialogContent>
        </Dialog>

        {/* Vehicle Documents & Cost Breakdown Dialog */}
        <Dialog open={!!docsVehicle} onOpenChange={(open) => !open && setDocsVehicle(null)}>
          <DialogContent>
            <DialogHeader>
              <DialogTitle>
                {docsVehicle ? `${docsVehicle.regId} · ${docsVehicle.model}` : "Vehicle Details"}
              </DialogTitle>
            </DialogHeader>
            {docsError && (
              <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                {docsError}
              </div>
            )}
            {docsLoading ? (
              <LoadingSpinner />
            ) : (
              <div className="space-y-4">
                {vehicleCost && (
                  <div className="grid grid-cols-3 gap-2 rounded-md border border-border bg-muted/40 p-3 text-xs">
                    <div>
                      <p className="text-muted-foreground">Fuel Cost</p>
                      <p className="font-semibold">₹{Number(vehicleCost.fuelCost).toLocaleString()}</p>
                    </div>
                    <div>
                      <p className="text-muted-foreground">Maint. Cost</p>
                      <p className="font-semibold">₹{Number(vehicleCost.maintenanceCost).toLocaleString()}</p>
                    </div>
                    <div>
                      <p className="text-muted-foreground">Total Op. Cost</p>
                      <p className="font-semibold">₹{Number(vehicleCost.totalOperationalCost).toLocaleString()}</p>
                    </div>
                  </div>
                )}

                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <h4 className="text-sm font-medium">Documents</h4>
                    {canEdit && (
                      <label className="inline-flex cursor-pointer items-center gap-1 rounded-md border border-border px-2.5 py-1 text-xs hover:bg-muted">
                        <Upload className="h-3.5 w-3.5" />
                        Upload
                        <input
                          type="file"
                          accept=".pdf,.png,.jpg,.jpeg"
                          className="hidden"
                          onChange={handleUploadDocument}
                        />
                      </label>
                    )}
                  </div>
                  {documents.length === 0 ? (
                    <p className="text-xs text-muted-foreground">No documents uploaded</p>
                  ) : (
                    <div className="space-y-1.5">
                      {documents.map((doc) => (
                        <div
                          key={doc.id}
                          className="flex items-center justify-between rounded-md border border-border px-3 py-2 text-xs"
                        >
                          <span className="truncate font-medium">{doc.fileName}</span>
                          <div className="flex items-center gap-2">
                            <Button
                              size="sm"
                              variant="ghost"
                              onClick={() => handleDownloadDocument(doc)}
                              title="Download"
                            >
                              <Download className="h-3.5 w-3.5" />
                            </Button>
                            {canEdit && (
                              <Button
                                size="sm"
                                variant="ghost"
                                onClick={() => handleDeleteDocument(doc.id)}
                                title="Delete"
                              >
                                <Trash2 className="h-3.5 w-3.5 text-red-500" />
                              </Button>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}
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
                <TableHead>Reg No.</TableHead>
                <TableHead>Make/Model</TableHead>
                <TableHead>Type</TableHead>
                <TableHead>Region</TableHead>
                <TableHead>Capacity</TableHead>
                <TableHead>Odometer</TableHead>
                <TableHead>Acq. Cost</TableHead>
                <TableHead>Status</TableHead>
                <TableHead>Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow>
                  <TableCell colSpan={9}>
                    <LoadingSpinner />
                  </TableCell>
                </TableRow>
              ) : vehicles.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={9} className="text-center text-muted-foreground">
                    No vehicles found
                  </TableCell>
                </TableRow>
              ) : (
                vehicles.map((v) => (
                  <TableRow key={v.id}>
                    <TableCell className="font-mono text-xs">{v.regId}</TableCell>
                    <TableCell>{v.model}</TableCell>
                    <TableCell>{v.type}</TableCell>
                    <TableCell>{v.region || "—"}</TableCell>
                    <TableCell>{Number(v.maxLoad).toLocaleString()} kg</TableCell>
                    <TableCell>{Number(v.odometer).toLocaleString()}</TableCell>
                    <TableCell>₹{Number(v.acquisitionCost).toLocaleString()}</TableCell>
                    <TableCell>
                      <StatusBadge status={v.status} />
                    </TableCell>
                    <TableCell>
                      <div className="flex items-center gap-1">
                        {v.status === "ON_TRIP" && (
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={() => setMapVehicle(v)}
                            title="View Map"
                          >
                            <MapPin className="mr-1 h-3.5 w-3.5 text-orange-500" />
                            View Map
                          </Button>
                        )}
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => openDetailsDialog(v)}
                          title="Documents & Costs"
                        >
                          <FileText className="h-4 w-4" />
                        </Button>
                        {canEdit && (
                          <>
                            <Button
                              size="sm"
                              variant="ghost"
                              onClick={() => openEditDialog(v)}
                              title="Edit"
                            >
                              <Pencil className="h-4 w-4" />
                            </Button>
                            {v.status !== "RETIRED" && v.status !== "ON_TRIP" && (
                              <Button
                                size="sm"
                                variant="ghost"
                                onClick={() => handleRetire(v.id)}
                                title="Retire"
                              >
                                <Ban className="h-4 w-4 text-orange-500" />
                              </Button>
                            )}
                            {v.status !== "ON_TRIP" && (
                              <Button
                                size="sm"
                                variant="ghost"
                                onClick={() => handleDelete(v.id)}
                                title="Delete"
                              >
                                <Trash2 className="h-4 w-4 text-red-500" />
                              </Button>
                            )}
                          </>
                        )}
                      </div>
                    </TableCell>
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
              <div key={i} className="h-28 animate-pulse rounded-md border border-border bg-card" />
            ))
          ) : vehicles.length === 0 ? (
            <p className="py-8 text-center text-sm text-muted-foreground">No vehicles found</p>
          ) : (
            vehicles.map((v) => (
              <div key={v.id} className="rounded-md border border-border bg-card p-4">
                <div className="flex items-center justify-between">
                  <span className="font-mono text-xs font-medium text-foreground">{v.regId}</span>
                  <StatusBadge status={v.status} />
                </div>
                <p className="mt-2 text-sm text-foreground">{v.model}</p>
                <div className="mt-1 flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-muted-foreground">
                  <span>{v.type}</span>
                  {v.region && <span>{v.region}</span>}
                  <span>{Number(v.maxLoad).toLocaleString()} kg</span>
                  <span>{Number(v.odometer).toLocaleString()} km</span>
                </div>
                <div className="mt-2 flex items-center justify-between">
                  <span className="text-xs text-muted-foreground">
                    Acq. Cost: ₹{Number(v.acquisitionCost).toLocaleString()}
                  </span>
                  <div className="flex gap-1">
                    {v.status === "ON_TRIP" && (
                      <Button size="sm" variant="secondary" onClick={() => setMapVehicle(v)}>
                        <MapPin className="mr-1 h-3.5 w-3.5" />
                        View Map
                      </Button>
                    )}
                    <Button size="sm" variant="outline" onClick={() => openDetailsDialog(v)}>
                      Docs
                    </Button>
                    {canEdit && v.status !== "RETIRED" && v.status !== "ON_TRIP" && (
                      <Button size="sm" variant="outline" onClick={() => handleRetire(v.id)}>
                        Retire
                      </Button>
                    )}
                  </div>
                </div>
              </div>
            ))
          )}
        </div>

        <Pagination
          currentPage={page}
          totalPages={totalPages}
          onPageChange={setPage}
        />

        <TrackingMapModal
          open={!!mapVehicle}
          onOpenChange={(open) => !open && setMapVehicle(null)}
          vehicleId={mapVehicle?.id ?? null}
          title={mapVehicle ? `Live Tracking · ${mapVehicle.regId} (${mapVehicle.model})` : undefined}
        />
      </div>
    </div>
  );
}
