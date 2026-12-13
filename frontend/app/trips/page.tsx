"use client";

import { useCallback, useEffect, useState } from "react";
import { TopBar } from "@/components/topbar";
import { StatusBadge } from "@/components/status-badge";
import { TripStepper } from "@/components/trip-stepper";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { API_ENDPOINTS, apiFetch } from "@/lib/api";
import { useAuth } from "@/context/auth-context";
import { formatEta, toBackendRole } from "@/lib/utils";
import type { Driver, PagedResponse, Trip, Vehicle } from "@/lib/types";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { tripSchema } from "@/lib/validations";
import { TrackingMapModal } from "@/components/tracking-map-modal";
import { MapPin, Trash2, Upload } from "lucide-react";

interface TripForm {
  source: string;
  destination: string;
  vehicleId: string;
  driverId: string;
  weight: string;
  plannedDistance: string;
}

const emptyForm: TripForm = {
  source: "",
  destination: "",
  vehicleId: "",
  driverId: "",
  weight: "",
  plannedDistance: "",
};

const LIVE_POLL_MS = 20000;

export default function TripsPage() {
  const { user } = useAuth();
  const roleKey = user ? toBackendRole(user.role) : null;
  const canEdit = roleKey === "FLEET_MANAGER" || roleKey === "DISPATCHER";

  const [availableVehicles, setAvailableVehicles] = useState<Vehicle[]>([]);
  const [availableDrivers, setAvailableDrivers] = useState<Driver[]>([]);
  const [depots, setDepots] = useState<string[]>([]);
  const [liveTrips, setLiveTrips] = useState<Trip[]>([]);
  const [selectedTripId, setSelectedTripId] = useState<number | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [boardError, setBoardError] = useState<string | null>(null);

  // Complete trip dialog state
  const [completingTrip, setCompletingTrip] = useState<Trip | null>(null);
  const [finalOdometer, setFinalOdometer] = useState("");
  const [fuelConsumed, setFuelConsumed] = useState("");
  const [revenue, setRevenue] = useState("");
  const [completing, setCompleting] = useState(false);

  // Live tracking map modal state (opens only when user clicks View Map)
  const [mapTarget, setMapTarget] = useState<{
    vehicleId: number;
    tripId: number;
    title: string;
  } | null>(null);

  const {
    register,
    handleSubmit,
    watch,
    reset,
    formState: { errors, isSubmitting },
    setError: setFormError,
  } = useForm<TripForm>({
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    resolver: zodResolver(tripSchema) as any,
    defaultValues: emptyForm,
  });

  const vehicleId = watch("vehicleId");
  const weightInput = watch("weight");

  const selectedVehicle = availableVehicles.find((v) => String(v.id) === vehicleId);
  const cargoWeight = Number(weightInput) || 0;
  const capacityExceeded = !!selectedVehicle && cargoWeight > Number(selectedVehicle.maxLoad);

  const refreshResources = useCallback(() => {
    Promise.all([
      apiFetch<Vehicle[]>(API_ENDPOINTS.vehicles.available).catch(() => []),
      apiFetch<PagedResponse<Driver>>(API_ENDPOINTS.drivers.list, {
        params: { status: "AVAILABLE", licenseValid: true, size: 100 },
      })
        .then((res) => res.content ?? [])
        .catch(() => []),
      apiFetch<Trip[]>(API_ENDPOINTS.trips.live).catch(() => []),
    ]).then(([vehicles, drivers, trips]) => {
      setAvailableVehicles(vehicles);
      setAvailableDrivers(drivers);
      setLiveTrips(trips);
    });
  }, []);

  useEffect(() => {
    apiFetch<string[]>(API_ENDPOINTS.depots).then(setDepots).catch(() => {});
    refreshResources();
    const interval = setInterval(() => {
      apiFetch<Trip[]>(API_ENDPOINTS.trips.live).then(setLiveTrips).catch(() => {});
    }, LIVE_POLL_MS);
    return () => clearInterval(interval);
  }, [refreshResources]);

  async function submitTrip(data: TripForm, autoDispatch: boolean) {
    if (capacityExceeded) return;
    setBoardError(null);
    try {
      const created = await apiFetch<Trip>(API_ENDPOINTS.trips.list, {
        method: "POST",
        body: JSON.stringify({
          source: data.source.trim(),
          destination: data.destination.trim(),
          vehicleId: Number(data.vehicleId),
          driverId: Number(data.driverId),
          weight: Number(data.weight),
          plannedDistance: Number(data.plannedDistance),
        }),
      });
      if (autoDispatch) {
        await apiFetch(API_ENDPOINTS.trips.dispatch(created.id), { method: "POST" });
      }
      reset(emptyForm);
      setSelectedTripId(created.id);
      refreshResources();
    } catch (err) {
      setFormError("root", {
        message: err instanceof Error ? err.message : "Could not save trip",
      });
    }
  }

  async function handleDispatchTrip(tripId: number) {
    setBoardError(null);
    try {
      await apiFetch(API_ENDPOINTS.trips.dispatch(tripId), { method: "POST" });
      refreshResources();
    } catch (err) {
      setBoardError(err instanceof Error ? err.message : "Could not dispatch trip");
    }
  }

  function openCompleteDialog(trip: Trip) {
    setCompletingTrip(trip);
    setFinalOdometer("");
    setFuelConsumed("");
    setRevenue("");
  }

  async function handleConfirmComplete(e: React.FormEvent) {
    e.preventDefault();
    if (!completingTrip) return;
    setCompleting(true);
    setBoardError(null);
    try {
      await apiFetch(API_ENDPOINTS.trips.complete(completingTrip.id), {
        method: "PATCH",
        body: JSON.stringify({
          finalOdometer: finalOdometer ? Number(finalOdometer) : undefined,
          fuelConsumed: fuelConsumed ? Number(fuelConsumed) : undefined,
          revenue: revenue ? Number(revenue) : undefined,
        }),
      });
      setCompletingTrip(null);
      refreshResources();
    } catch (err) {
      setBoardError(err instanceof Error ? err.message : "Could not complete trip");
    } finally {
      setCompleting(false);
    }
  }

  async function handleCancelTrip(tripId: number) {
    setBoardError(null);
    try {
      await apiFetch(API_ENDPOINTS.trips.cancel(tripId), { method: "PATCH" });
      refreshResources();
    } catch (err) {
      setBoardError(err instanceof Error ? err.message : "Could not cancel trip");
    }
  }

  async function handleDeleteTrip(tripId: number) {
    setBoardError(null);
    try {
      await apiFetch(API_ENDPOINTS.trips.byId(tripId), { method: "DELETE" });
      refreshResources();
    } catch (err) {
      setBoardError(err instanceof Error ? err.message : "Could not delete trip");
    }
  }

  async function handleBulkCsv(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setBoardError(null);
    const formData = new FormData();
    formData.append("file", file);
    try {
      await apiFetch(API_ENDPOINTS.trips.bulkTrip, { method: "POST", body: formData });
      refreshResources();
    } catch (err) {
      setBoardError(err instanceof Error ? err.message : "CSV import failed");
    }
  }

  const selectedTrip = liveTrips.find((t) => t.id === selectedTripId);

  return (
    <div>
      <TopBar searchPlaceholder="Search trips..." />

      <div className="p-6">
        <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
          <TripStepper currentStatus={selectedTrip?.lifecycle ?? "DRAFT"} />
          {canEdit && (
            <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-md border border-border bg-card px-3 py-1.5 text-xs font-medium text-foreground hover:bg-muted">
              <Upload className="h-3.5 w-3.5" />
              Import Trips CSV
              <input type="file" accept=".csv" className="hidden" onChange={handleBulkCsv} />
            </label>
          )}
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          {/* Create trip form */}
          <div className="rounded-md border border-border bg-card p-4">
            <button
              onClick={() => setShowForm((prev) => !prev)}
              className="mb-4 flex w-full items-center justify-between text-sm font-medium text-foreground md:cursor-default md:pointer-events-none"
            >
              <span>Create Trip</span>
              <span className="text-xs text-muted-foreground md:hidden">
                {showForm ? "Hide" : "Show"}
              </span>
            </button>
            <div className={showForm ? "block" : "hidden md:block"}>
              <form
                onSubmit={handleSubmit((data) => submitTrip(data, true))}
                className="space-y-3"
              >
                {errors.root && (
                  <div className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                    {errors.root.message}
                  </div>
                )}

                <datalist id="depots-list">
                  {depots.map((d) => (
                    <option key={d} value={d} />
                  ))}
                </datalist>

                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">From</label>
                  <Input list="depots-list" placeholder="Origin depot" {...register("source")} />
                  {errors.source && <p className="text-xs text-red-500">{errors.source.message}</p>}
                </div>

                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">To</label>
                  <Input
                    list="depots-list"
                    placeholder="Destination depot"
                    {...register("destination")}
                  />
                  {errors.destination && (
                    <p className="text-xs text-red-500">{errors.destination.message}</p>
                  )}
                </div>

                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Vehicle (available only)</label>
                  <select
                    className="flex h-10 w-full rounded-md border border-input bg-transparent px-3 py-2 text-sm ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                    {...register("vehicleId")}
                  >
                    <option value="">Select vehicle</option>
                    {availableVehicles.map((v) => (
                      <option key={v.id} value={String(v.id)}>
                        {v.regId} · {v.model} — {v.maxLoad} kg capacity
                      </option>
                    ))}
                  </select>
                  {errors.vehicleId && (
                    <p className="text-xs text-red-500">{errors.vehicleId.message}</p>
                  )}
                </div>

                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">Driver (available only)</label>
                  <select
                    className="flex h-10 w-full rounded-md border border-input bg-transparent px-3 py-2 text-sm ring-offset-background focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                    {...register("driverId")}
                  >
                    <option value="">Select driver</option>
                    {availableDrivers.map((d) => (
                      <option key={d.id} value={String(d.id)}>
                        {d.name} ({d.category})
                      </option>
                    ))}
                  </select>
                  {errors.driverId && (
                    <p className="text-xs text-red-500">{errors.driverId.message}</p>
                  )}
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Cargo Weight (kg)</label>
                    <Input type="number" step="0.01" {...register("weight")} />
                    {errors.weight && (
                      <p className="text-xs text-red-500">{errors.weight.message}</p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs text-muted-foreground">Planned Distance (km)</label>
                    <Input type="number" step="0.01" {...register("plannedDistance")} />
                    {errors.plannedDistance && (
                      <p className="text-xs text-red-500">{errors.plannedDistance.message}</p>
                    )}
                  </div>
                </div>

                {capacityExceeded && selectedVehicle && (
                  <div className="rounded-md border border-red-500/30 bg-red-500/10 p-3 text-xs text-red-500">
                    <p>Vehicle Capacity {selectedVehicle.maxLoad} kg</p>
                    <p>Cargo Weight {cargoWeight} kg</p>
                    <p className="mt-1 font-medium">
                      ✗ Capacity exceeded by {cargoWeight - Number(selectedVehicle.maxLoad)} kg — dispatch blocked
                    </p>
                  </div>
                )}

                {canEdit && (
                  <div className="flex flex-wrap gap-2 pt-2">
                    <Button type="submit" disabled={capacityExceeded || isSubmitting}>
                      {isSubmitting ? "Dispatching…" : "Create & Dispatch"}
                    </Button>
                    <Button
                      type="button"
                      variant="secondary"
                      disabled={capacityExceeded || isSubmitting}
                      onClick={handleSubmit((data) => submitTrip(data, false))}
                    >
                      Save as Draft
                    </Button>
                    <Button type="button" variant="outline" onClick={() => reset(emptyForm)}>
                      Reset
                    </Button>
                  </div>
                )}
              </form>
            </div>
          </div>

          {/* Live board */}
          <div className="rounded-md border border-border bg-card p-4">
            <h3 className="mb-4 text-sm font-medium text-foreground">Live Board</h3>
            {boardError && (
              <div className="mb-3 rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-500">
                {boardError}
              </div>
            )}
            <div className="space-y-3">
              {liveTrips.length === 0 ? (
                <p className="text-sm text-muted-foreground">No active or draft trips</p>
              ) : (
                liveTrips.map((trip) => (
                  <div
                    key={trip.id}
                    className={`rounded-md border p-3 ${
                      selectedTripId === trip.id ? "border-orange-500" : "border-border"
                    }`}
                    onClick={() => setSelectedTripId(trip.id)}
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-medium text-foreground">Trip #{trip.id}</span>
                      <StatusBadge status={trip.lifecycle} />
                    </div>
                    <p className="mt-1 text-xs text-muted-foreground">
                      {trip.source} → {trip.destination} ({trip.weight} kg · {trip.plannedDistance} km)
                    </p>
                    <p className="mt-1 text-xs text-muted-foreground">
                      {trip.vehicleName ?? "Unassigned"} / {trip.driverName ?? "Unassigned"}
                    </p>
                    {trip.eta && (
                      <p className="mt-1 text-xs text-muted-foreground">ETA: {formatEta(trip.eta)}</p>
                    )}

                    <div className="mt-2 flex flex-wrap gap-2">
                      {trip.lifecycle === "DISPATCHED" && (
                        <Button
                          size="sm"
                          variant="secondary"
                          onClick={(e) => {
                            e.stopPropagation();
                            setMapTarget({
                              vehicleId: trip.vehicleId,
                              tripId: trip.id,
                              title: `Trip #${trip.id} · ${trip.source} → ${trip.destination}`,
                            });
                          }}
                        >
                          <MapPin className="mr-1 h-3.5 w-3.5" />
                          View Map
                        </Button>
                      )}

                      {canEdit && trip.lifecycle === "DISPATCHED" && (
                        <>
                          <Button
                            size="sm"
                            variant="default"
                            onClick={(e) => {
                              e.stopPropagation();
                              openCompleteDialog(trip);
                            }}
                          >
                            Complete
                          </Button>
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleCancelTrip(trip.id);
                            }}
                          >
                            Cancel
                          </Button>
                        </>
                      )}

                      {canEdit && trip.lifecycle === "DRAFT" && (
                        <>
                          <Button
                            size="sm"
                            variant="default"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleDispatchTrip(trip.id);
                            }}
                          >
                            Dispatch
                          </Button>
                          <Button
                            size="sm"
                            variant="outline"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleCancelTrip(trip.id);
                            }}
                          >
                            Cancel
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleDeleteTrip(trip.id);
                            }}
                            title="Delete draft"
                          >
                            <Trash2 className="h-4 w-4 text-red-500" />
                          </Button>
                        </>
                      )}
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>

        <Dialog open={!!completingTrip} onOpenChange={(open) => !open && setCompletingTrip(null)}>
          <DialogContent>
            <DialogHeader>
              <DialogTitle>
                Complete Trip {completingTrip ? `#${completingTrip.id}` : ""}
              </DialogTitle>
            </DialogHeader>
            <form onSubmit={handleConfirmComplete} className="space-y-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Final Odometer (optional)</label>
                <Input
                  type="number"
                  step="0.01"
                  placeholder="Leave blank to add planned distance"
                  value={finalOdometer}
                  onChange={(e) => setFinalOdometer(e.target.value)}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Fuel Consumed (L)</label>
                <Input
                  type="number"
                  step="0.01"
                  placeholder="e.g. 42.5"
                  value={fuelConsumed}
                  onChange={(e) => setFuelConsumed(e.target.value)}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Revenue (₹)</label>
                <Input
                  type="number"
                  step="0.01"
                  placeholder="e.g. 12000"
                  value={revenue}
                  onChange={(e) => setRevenue(e.target.value)}
                />
              </div>
              <Button type="submit" className="w-full" disabled={completing}>
                {completing ? "Completing..." : "Mark Completed"}
              </Button>
            </form>
          </DialogContent>
        </Dialog>

        <TrackingMapModal
          open={!!mapTarget}
          onOpenChange={(open) => !open && setMapTarget(null)}
          vehicleId={mapTarget?.vehicleId ?? null}
          tripId={mapTarget?.tripId ?? null}
          title={mapTarget?.title}
        />

        <p className="mt-4 text-xs text-muted-foreground">
          On complete: odometer → fuel consumed → revenue → Vehicle & Driver Available
        </p>
      </div>
    </div>
  );
}
