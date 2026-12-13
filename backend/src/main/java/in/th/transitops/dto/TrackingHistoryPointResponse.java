package in.th.transitops.dto;

import in.th.transitops.entity.TrackingHistoryPoint;
import in.th.transitops.enums.JourneyProgressStatus;
import in.th.transitops.enums.VehicleTrackingStatus;

import java.time.Instant;

public record TrackingHistoryPointResponse(
        long id,
        long vehicleId,
        long tripId,
        double latitude,
        double longitude,
        double speed,
        Double heading,
        Boolean ignitionStatus,
        VehicleTrackingStatus trackingStatus,
        JourneyProgressStatus journeyProgressStatus,
        Double remainingDistanceKm,
        Instant gpsTimestamp
) {
    public static TrackingHistoryPointResponse fromEntity(TrackingHistoryPoint point) {
        return new TrackingHistoryPointResponse(
                point.getId(),
                point.getVehicleId(),
                point.getTripId(),
                point.getLatitude(),
                point.getLongitude(),
                point.getSpeed(),
                point.getHeading(),
                point.getIgnitionStatus(),
                point.getTrackingStatus(),
                point.getJourneyProgressStatus(),
                point.getRemainingDistanceKm(),
                point.getGpsTimestamp()
        );
    }
}
