package in.th.transitops.tracking;

import in.th.transitops.dto.GeoContextDto;
import in.th.transitops.dto.RoutePointDto;
import in.th.transitops.dto.TrackingSnapshotResponse;
import in.th.transitops.enums.JourneyProgressStatus;
import in.th.transitops.enums.VehicleTrackingStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class VehicleTrackingState {

    private long vehicleId;
    private long companyId;
    private Long tripId;
    private String vehicleRegId;
    private String vehicleModel;

    private double latitude;
    private double longitude;
    private double speed;
    private Double heading;
    private Boolean ignitionStatus;

    private Instant lastGpsTimestamp;
    private Instant lastServerTimestamp;

    private VehicleTrackingStatus trackingStatus = VehicleTrackingStatus.MOVING;
    private JourneyProgressStatus journeyProgressStatus = JourneyProgressStatus.DEPARTED;

    private int consecutiveStationaryCount;
    private Double stationaryAnchorLat;
    private Double stationaryAnchorLon;
    private Instant stationarySince;

    private String origin;
    private String destination;
    private Double originLat;
    private Double originLon;
    private Double destinationLat;
    private Double destinationLon;

    private Double totalRouteDistanceKm;
    private Double remainingDistanceKm;
    private Instant eta;
    private boolean routeFallback;
    private List<RoutePointDto> routePolyline = new ArrayList<>();

    private Instant lastRouteCalculatedAt;
    private Double lastRouteCalcLat;
    private Double lastRouteCalcLon;

    private GeoContextDto geoContext;
    private Instant lastGeoLookupAt;
    private Double lastGeoLat;
    private Double lastGeoLon;

    public TrackingSnapshotResponse toResponse(long staleThresholdMinutes) {
        boolean isStale = trackingStatus == VehicleTrackingStatus.LOCATION_STALE;
        String staleMessage = isStale
                ? "No GPS location update received for " + staleThresholdMinutes + "+ minutes; current vehicle position cannot be confirmed."
                : null;
        return new TrackingSnapshotResponse(
                vehicleId,
                vehicleRegId,
                vehicleModel,
                tripId,
                latitude,
                longitude,
                speed,
                heading,
                ignitionStatus,
                lastGpsTimestamp,
                lastServerTimestamp,
                trackingStatus,
                journeyProgressStatus,
                remainingDistanceKm,
                totalRouteDistanceKm,
                eta,
                routeFallback,
                isStale,
                staleMessage,
                originLat,
                originLon,
                destinationLat,
                destinationLon,
                routePolyline == null ? List.of() : List.copyOf(routePolyline),
                geoContext
        );
    }
}
