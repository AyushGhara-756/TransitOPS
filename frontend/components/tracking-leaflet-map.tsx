"use client";

import { useEffect, useRef } from "react";
import type LType from "leaflet";
import type { RoutePoint, TrackingHistoryPoint, VehicleTrackingStatus } from "@/lib/types";

interface TrackingLeafletMapProps {
  latitude: number;
  longitude: number;
  heading?: number | null;
  trackingStatus: VehicleTrackingStatus;
  stale: boolean;
  originLat?: number | null;
  originLon?: number | null;
  destinationLat?: number | null;
  destinationLon?: number | null;
  originLabel?: string | null;
  destinationLabel?: string | null;
  vehicleLabel?: string | null;
  routePolyline: RoutePoint[];
  historyPoints?: TrackingHistoryPoint[];
}

function buildVehicleIcon(L: typeof LType, heading: number | null | undefined, status: VehicleTrackingStatus, stale: boolean) {
  const rotation = typeof heading === "number" && Number.isFinite(heading) ? heading : 0;
  const fill = stale || status === "LOCATION_STALE"
    ? "#ef4444"
    : status === "HALTED"
      ? "#f97316"
      : "#22c55e";
  const opacity = stale || status === "LOCATION_STALE" ? "0.65" : "1";
  const ring = stale || status === "LOCATION_STALE" ? "border: 2px dashed #ef4444;" : "border: 2px solid #ffffff;";

  return L.divIcon({
    className: "transitops-vehicle-marker",
    iconSize: [36, 36],
    iconAnchor: [18, 18],
    html: `
      <div style="width:36px;height:36px;border-radius:9999px;background:${fill};opacity:${opacity};${ring}display:flex;align-items:center;justify-content:center;box-shadow:0 4px 12px rgba(0,0,0,0.35);">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#ffffff" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" style="transform:rotate(${rotation}deg);transition:transform 300ms ease;">
          <polygon points="12 2 19 21 12 17 5 21 12 2"></polygon>
        </svg>
      </div>
    `,
  });
}

function buildEndpointIcon(L: typeof LType, label: string, color: string) {
  return L.divIcon({
    className: "transitops-endpoint-marker",
    iconSize: [28, 28],
    iconAnchor: [14, 14],
    html: `
      <div style="width:28px;height:28px;border-radius:9999px;background:${color};border:2px solid #ffffff;color:#ffffff;font-size:10px;font-weight:700;display:flex;align-items:center;justify-content:center;box-shadow:0 2px 8px rgba(0,0,0,0.3);">
        ${label}
      </div>
    `,
  });
}

export function TrackingLeafletMap({
  latitude,
  longitude,
  heading,
  trackingStatus,
  stale,
  originLat,
  originLon,
  destinationLat,
  destinationLon,
  originLabel,
  destinationLabel,
  vehicleLabel,
  routePolyline,
  historyPoints = [],
}: TrackingLeafletMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<LType.Map | null>(null);
  const leafletRef = useRef<typeof LType | null>(null);
  const vehicleMarkerRef = useRef<LType.Marker | null>(null);
  const originMarkerRef = useRef<LType.Marker | null>(null);
  const destMarkerRef = useRef<LType.Marker | null>(null);
  const routeLayerRef = useRef<LType.Polyline | null>(null);
  const historyLayerRef = useRef<LType.Polyline | null>(null);
  const animFrameRef = useRef<number | null>(null);
  const hasFittedBoundsRef = useRef(false);

  useEffect(() => {
    let active = true;
    const container = containerRef.current;
    if (!container) return;

    import("leaflet").then((mod) => {
      if (!active || !containerRef.current) return;
      const L = mod.default ?? mod;
      leafletRef.current = L;

      const initialLat = latitude || originLat || 12.9716;
      const initialLon = longitude || originLon || 77.5946;

      const map = L.map(containerRef.current, {
        center: [initialLat, initialLon],
        zoom: 11,
        zoomControl: true,
      });
      L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
        attribution: "&copy; OpenStreetMap contributors",
        maxZoom: 19,
      }).addTo(map);

      mapRef.current = map;
      hasFittedBoundsRef.current = false;
      setTimeout(() => map.invalidateSize(), 150);
    });

    return () => {
      active = false;
      if (animFrameRef.current != null) {
        cancelAnimationFrame(animFrameRef.current);
      }
      if (mapRef.current) {
        mapRef.current.remove();
        mapRef.current = null;
      }
      leafletRef.current = null;
      vehicleMarkerRef.current = null;
      originMarkerRef.current = null;
      destMarkerRef.current = null;
      routeLayerRef.current = null;
      historyLayerRef.current = null;
    };
    // Initialize Leaflet map instance once on mount
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    const L = leafletRef.current;
    if (!map || !L) return;

    // Origin marker
    if (originLat != null && originLon != null) {
      if (!originMarkerRef.current) {
        originMarkerRef.current = L.marker([originLat, originLon], {
          icon: buildEndpointIcon(L, "A", "#059669"),
        })
          .bindPopup(`<strong>Origin</strong><br/>${originLabel ?? "Start"}`)
          .addTo(map);
      } else {
        originMarkerRef.current.setLatLng([originLat, originLon]);
      }
    }

    // Destination marker
    if (destinationLat != null && destinationLon != null) {
      if (!destMarkerRef.current) {
        destMarkerRef.current = L.marker([destinationLat, destinationLon], {
          icon: buildEndpointIcon(L, "B", "#7c3aed"),
        })
          .bindPopup(`<strong>Destination</strong><br/>${destinationLabel ?? "End"}`)
          .addTo(map);
      } else {
        destMarkerRef.current.setLatLng([destinationLat, destinationLon]);
      }
    }

    // Road route polyline
    if (routePolyline.length > 1) {
      const latLngs: LType.LatLngExpression[] = routePolyline.map((pt) => [pt.lat, pt.lon]);
      if (!routeLayerRef.current) {
        routeLayerRef.current = L.polyline(latLngs, {
          color: "#2563eb",
          weight: 4,
          opacity: 0.85,
        }).addTo(map);
      } else {
        routeLayerRef.current.setLatLngs(latLngs);
      }
    }

    // Breadcrumb history trail
    if (historyPoints.length > 1) {
      const trail: LType.LatLngExpression[] = historyPoints.map((pt) => [pt.latitude, pt.longitude]);
      if (!historyLayerRef.current) {
        historyLayerRef.current = L.polyline(trail, {
          color: "#f97316",
          weight: 3,
          dashArray: "6 6",
          opacity: 0.9,
        }).addTo(map);
      } else {
        historyLayerRef.current.setLatLngs(trail);
      }
    } else if (historyLayerRef.current) {
      historyLayerRef.current.remove();
      historyLayerRef.current = null;
    }

    // Vehicle marker with smooth animated transition
    const hasCoords = latitude !== 0 || longitude !== 0;
    if (hasCoords) {
      const icon = buildVehicleIcon(L, heading, trackingStatus, stale);
      const popupText = `<strong>${vehicleLabel ?? "Vehicle"}</strong><br/>Status: ${
        stale ? "LOCATION_STALE (Unconfirmed)" : trackingStatus
      }`;

      if (!vehicleMarkerRef.current) {
        vehicleMarkerRef.current = L.marker([latitude, longitude], { icon, zIndexOffset: 500 })
          .bindPopup(popupText)
          .addTo(map);
      } else {
        vehicleMarkerRef.current.setIcon(icon);
        vehicleMarkerRef.current.setPopupContent(popupText);

        const currentPos = vehicleMarkerRef.current.getLatLng();
        if (currentPos.lat !== latitude || currentPos.lng !== longitude) {
          if (animFrameRef.current != null) {
            cancelAnimationFrame(animFrameRef.current);
          }
          const startLat = currentPos.lat;
          const startLon = currentPos.lng;
          const durationMs = 750;
          const startTime = performance.now();

          const step = (now: number) => {
            const elapsed = Math.min(1, (now - startTime) / durationMs);
            const eased = 1 - Math.pow(1 - elapsed, 3);
            const nextLat = startLat + (latitude - startLat) * eased;
            const nextLon = startLon + (longitude - startLon) * eased;
            vehicleMarkerRef.current?.setLatLng([nextLat, nextLon]);
            if (elapsed < 1) {
              animFrameRef.current = requestAnimationFrame(step);
            }
          };
          animFrameRef.current = requestAnimationFrame(step);
        }
      }
    }

    if (!hasFittedBoundsRef.current) {
      const boundsPoints: LType.LatLngExpression[] = [];
      if (hasCoords) boundsPoints.push([latitude, longitude]);
      if (originLat != null && originLon != null) boundsPoints.push([originLat, originLon]);
      if (destinationLat != null && destinationLon != null) boundsPoints.push([destinationLat, destinationLon]);
      if (boundsPoints.length > 1) {
        map.fitBounds(L.latLngBounds(boundsPoints), { padding: [40, 40], maxZoom: 13 });
        hasFittedBoundsRef.current = true;
      } else if (boundsPoints.length === 1) {
        map.setView(boundsPoints[0], 13);
        hasFittedBoundsRef.current = true;
      }
    }
  }, [
    latitude,
    longitude,
    heading,
    trackingStatus,
    stale,
    originLat,
    originLon,
    destinationLat,
    destinationLon,
    originLabel,
    destinationLabel,
    vehicleLabel,
    routePolyline,
    historyPoints,
  ]);

  return (
    <div
      ref={containerRef}
      className="h-[380px] w-full rounded-lg border border-border bg-muted/30 overflow-hidden"
    />
  );
}
