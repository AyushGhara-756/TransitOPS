package in.th.transitops.dto;

import in.th.transitops.enums.JourneyProgressStatus;
import in.th.transitops.enums.VehicleTrackingStatus;

import java.time.Instant;
import java.util.List;

public record TrackingSnapshotResponse(
        long vehicleId,
        String vehicleRegId,
        String vehicleModel,
        Long tripId,
        double latitude,
        double longitude,
        double speed,
        Double heading,
        Boolean ignitionStatus,
        Instant lastGpsTimestamp,
        Instant lastServerTimestamp,
        VehicleTrackingStatus trackingStatus,
        JourneyProgressStatus journeyProgressStatus,
        Double remainingDistanceKm,
        Double totalRouteDistanceKm,
        Instant eta,
        boolean routeFallback,
        boolean stale,
        String staleMessage,
        Double originLat,
        Double originLon,
        Double destinationLat,
        Double destinationLon,
        List<RoutePointDto> routePolyline,
        GeoContextDto geoContext
) {
}
