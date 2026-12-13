"use client";

import { useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { StatusBadge } from "@/components/status-badge";
import { LoadingSpinner } from "@/components/LoadingSpinner";
import { TrackingLeafletMap } from "@/components/tracking-leaflet-map";
import { API_ENDPOINTS, apiFetch, getWebSocketUrl } from "@/lib/api";
import { getAccessToken } from "@/lib/token";
import { formatEta } from "@/lib/utils";
import type { TrackingHistoryPoint, TrackingSnapshot } from "@/lib/types";
import { AlertTriangle, Clock, Compass, History, MapPin, Navigation, Wifi, WifiOff } from "lucide-react";

interface TrackingMapModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  vehicleId: number | null;
  tripId?: number | null;
  title?: string;
}

export function TrackingMapModal({
  open,
  onOpenChange,
  vehicleId,
  tripId,
  title,
}: TrackingMapModalProps) {
  const [snapshot, setSnapshot] = useState<TrackingSnapshot | null>(null);
  const [history, setHistory] = useState<TrackingHistoryPoint[]>([]);
  const [showHistory, setShowHistory] = useState(false);
  const [loadedKey, setLoadedKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [wsConnected, setWsConnected] = useState(false);

  const requestKey = open && (vehicleId || tripId) ? `${tripId ?? ""}:${vehicleId ?? ""}` : null;
  const loading = Boolean(requestKey && loadedKey !== requestKey);

  useEffect(() => {
    if (!requestKey || (!vehicleId && !tripId)) {
      return;
    }

    let cancelled = false;
    const endpoint = tripId
      ? API_ENDPOINTS.tracking.byTrip(tripId)
      : API_ENDPOINTS.tracking.byVehicle(vehicleId!);

    apiFetch<TrackingSnapshot>(endpoint)
      .then((data) => {
        if (!cancelled) {
          setSnapshot(data);
          setError(null);
          setHistory([]);
          setShowHistory(false);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "Could not load vehicle tracking");
          setSnapshot(null);
        }
      })
      .finally(() => {
        if (!cancelled) setLoadedKey(requestKey);
      });

    return () => {
      cancelled = true;
    };
  }, [requestKey, vehicleId, tripId]);

  const activeVehicleId = snapshot?.vehicleId ?? vehicleId;

  useEffect(() => {
    if (!open || !activeVehicleId) {
      return;
    }

    const token = getAccessToken();
    if (!token) {
      return;
    }

    const client = new Client({
      brokerURL: getWebSocketUrl(),
      connectHeaders: {
        Authorization: `Bearer ${token}`,
      },
      reconnectDelay: 5000,
      onConnect: () => {
        setWsConnected(true);
        client.subscribe(`/topic/tracking/${activeVehicleId}`, (frame) => {
          try {
            const next = JSON.parse(frame.body) as TrackingSnapshot;
            setSnapshot(next);
          } catch {
            // Ignore malformed STOMP frame
          }
        });
      },
      onDisconnect: () => setWsConnected(false),
      onStompError: () => setWsConnected(false),
      onWebSocketClose: () => setWsConnected(false),
    });

    client.activate();

    return () => {
      setWsConnected(false);
      void client.deactivate();
    };
  }, [open, activeVehicleId]);

  async function toggleHistory() {
    if (!snapshot?.tripId) return;
    if (showHistory) {
      setShowHistory(false);
      return;
    }
    try {
      const points = await apiFetch<TrackingHistoryPoint[]>(
        API_ENDPOINTS.tracking.tripHistory(snapshot.tripId)
      );
      setHistory(points);
      setShowHistory(true);
    } catch {
      setHistory([]);
      setShowHistory(true);
    }
  }

  const isLiveConnected = open && Boolean(activeVehicleId) && wsConnected;
  const isStale = Boolean(snapshot?.stale || snapshot?.trackingStatus === "LOCATION_STALE");
  const lastUpdatedText = snapshot?.lastGpsTimestamp
    ? new Date(snapshot.lastGpsTimestamp).toLocaleString()
    : "Awaiting first GPS ping";

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-5xl max-h-[92vh] overflow-y-auto">
        <DialogHeader>
          <div className="flex flex-wrap items-center justify-between gap-2 pr-6">
            <DialogTitle className="flex items-center gap-2">
              <MapPin className="h-4 w-4 text-orange-500" />
              {title ??
                (snapshot?.vehicleRegId
                  ? `Live Tracking · ${snapshot.vehicleRegId} (${snapshot.vehicleModel ?? ""})`
                  : "Live Vehicle Tracking")}
            </DialogTitle>
            <div className="flex items-center gap-2 text-xs">
              {isLiveConnected ? (
                <span className="inline-flex items-center gap-1 rounded-md border border-green-500/30 bg-green-500/10 px-2 py-0.5 text-green-500">
                  <Wifi className="h-3 w-3" />
                  Live Stream
                </span>
              ) : (
                <span className="inline-flex items-center gap-1 rounded-md border border-border bg-muted px-2 py-0.5 text-muted-foreground">
                  <WifiOff className="h-3 w-3" />
                  Connecting…
                </span>
              )}
            </div>
          </div>
        </DialogHeader>

        {loading ? (
          <div className="py-12">
            <LoadingSpinner />
          </div>
        ) : error ? (
          <div className="rounded-md border border-red-500/30 bg-red-500/10 p-4 text-sm text-red-500">
            {error}
          </div>
        ) : snapshot ? (
          <div className="space-y-4">
            {/* Status badges & last update timestamp */}
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-border bg-muted/30 px-3 py-2">
              <div className="flex flex-wrap items-center gap-2">
                <StatusBadge status={snapshot.trackingStatus} />
                <StatusBadge status={snapshot.journeyProgressStatus} />
                {snapshot.tripId && (
                  <span className="text-xs text-muted-foreground">Trip #{snapshot.tripId}</span>
                )}
              </div>
              <div className="flex items-center gap-3 text-xs text-muted-foreground">
                <span className="inline-flex items-center gap-1">
                  <Clock className="h-3.5 w-3.5" />
                  Last GPS: {lastUpdatedText}
                </span>
                {snapshot.tripId && (
                  <Button size="sm" variant="outline" onClick={toggleHistory}>
                    <History className="mr-1 h-3.5 w-3.5" />
                    {showHistory ? "Hide Trail" : "Route Trail"}
                  </Button>
                )}
              </div>
            </div>

            {/* Stale location warning */}
            {isStale && (
              <div className="flex items-start gap-2 rounded-md border border-red-500/40 bg-red-500/10 p-3 text-xs text-red-500">
                <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                <div>
                  <p className="font-semibold">LOCATION_STALE — Position Cannot Be Confirmed</p>
                  <p className="mt-0.5">
                    {snapshot.staleMessage ??
                      "No GPS update has been received for 15+ minutes. Marker shows the last known position, not live movement."}
                  </p>
                </div>
              </div>
            )}

            {/* Map canvas */}
            <TrackingLeafletMap
              latitude={snapshot.latitude}
              longitude={snapshot.longitude}
              heading={snapshot.heading}
              trackingStatus={snapshot.trackingStatus}
              stale={isStale}
              originLat={snapshot.originLat}
              originLon={snapshot.originLon}
              destinationLat={snapshot.destinationLat}
              destinationLon={snapshot.destinationLon}
              originLabel={snapshot.geoContext?.origin}
              destinationLabel={snapshot.geoContext?.destination}
              vehicleLabel={snapshot.vehicleRegId}
              routePolyline={snapshot.routePolyline ?? []}
              historyPoints={showHistory ? history : []}
            />

            {/* Metrics & Geographical context */}
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-md border border-border bg-card p-3">
                <p className="text-xs text-muted-foreground">Remaining Road Distance</p>
                <p className="mt-1 text-base font-semibold">
                  {snapshot.remainingDistanceKm != null
                    ? `${snapshot.remainingDistanceKm.toFixed(1)} km`
                    : "Calculating…"}
                </p>
                {snapshot.routeFallback && (
                  <p className="mt-0.5 text-[11px] text-amber-500">Fallback route estimate</p>
                )}
              </div>

              <div className="rounded-md border border-border bg-card p-3">
                <p className="text-xs text-muted-foreground">Estimated Arrival (ETA)</p>
                <p className="mt-1 text-base font-semibold">
                  {snapshot.eta ? formatEta(snapshot.eta) : "Pending"}
                </p>
                {snapshot.totalRouteDistanceKm != null && (
                  <p className="mt-0.5 text-[11px] text-muted-foreground">
                    Total route: {snapshot.totalRouteDistanceKm.toFixed(1)} km
                  </p>
                )}
              </div>

              <div className="rounded-md border border-border bg-card p-3">
                <p className="flex items-center gap-1 text-xs text-muted-foreground">
                  <Navigation className="h-3 w-3" /> Speed & Heading
                </p>
                <p className="mt-1 text-base font-semibold">{Math.round(snapshot.speed)} km/h</p>
                <p className="mt-0.5 flex items-center gap-1 text-[11px] text-muted-foreground">
                  <Compass className="h-3 w-3" />
                  {snapshot.heading != null ? `${Math.round(snapshot.heading)}°` : "Heading N/A"}
                  {snapshot.ignitionStatus != null &&
                    ` · Ignition ${snapshot.ignitionStatus ? "ON" : "OFF"}`}
                </p>
              </div>

              <div className="rounded-md border border-border bg-card p-3">
                <p className="text-xs text-muted-foreground">Geographical Context</p>
                <p className="mt-1 text-sm font-semibold truncate">
                  {snapshot.geoContext?.city || snapshot.geoContext?.region || "En Route"}
                </p>
                <p className="mt-0.5 text-[11px] text-muted-foreground truncate">
                  {snapshot.geoContext?.nearbyLandmark ||
                    `${snapshot.geoContext?.origin ?? "Origin"} → ${snapshot.geoContext?.destination ?? "Destination"}`}
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
              <span>
                Origin: <strong className="text-foreground">{snapshot.geoContext?.origin ?? "—"}</strong>
                {"  →  "}
                Destination:{" "}
                <strong className="text-foreground">{snapshot.geoContext?.destination ?? "—"}</strong>
              </span>
              {snapshot.geoContext?.region && (
                <span>Region / District: {snapshot.geoContext.region}</span>
              )}
            </div>
          </div>
        ) : null}
      </DialogContent>
    </Dialog>
  );
}
