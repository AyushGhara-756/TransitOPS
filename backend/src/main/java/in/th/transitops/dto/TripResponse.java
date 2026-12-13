package in.th.transitops.dto;

import in.th.transitops.entity.Trip;
import in.th.transitops.enums.TripLifecycle;

import java.math.BigDecimal;
import java.time.Instant;

public record TripResponse(
        long id,
        String source,
        String destination,
        long vehicleId,
        String vehicleName,
        long driverId,
        String driverName,
        BigDecimal weight,
        BigDecimal plannedDistance,
        TripLifecycle lifecycle,
        BigDecimal finalOdometer,
        BigDecimal fuelConsumed,
        BigDecimal revenue,
        Instant dispatchedAt,
        Instant completedAt,
        String eta,
        Double originLat,
        Double originLon,
        Double destinationLat,
        Double destinationLon
) {

    public TripResponse(
            long id,
            String source,
            String destination,
            long vehicleId,
            String vehicleName,
            long driverId,
            String driverName,
            BigDecimal weight,
            BigDecimal plannedDistance,
            TripLifecycle lifecycle,
            BigDecimal finalOdometer,
            BigDecimal fuelConsumed,
            BigDecimal revenue,
            Instant dispatchedAt,
            Instant completedAt,
            String eta
    ) {
        this(id, source, destination, vehicleId, vehicleName, driverId, driverName, weight, plannedDistance,
                lifecycle, finalOdometer, fuelConsumed, revenue, dispatchedAt, completedAt, eta,
                null, null, null, null);
    }

    public static TripResponse fromEntity(Trip trip) {
        return fromEntity(trip, null);
    }

    public static TripResponse fromEntity(Trip trip, String eta) {
        return new TripResponse(
                trip.getId(),
                trip.getSource(),
                trip.getDestination(),
                trip.getVehicle().getId(),
                displayName(trip.getVehicle().getRegId(), trip.getVehicle().getModel()),
                trip.getDriver().getId(),
                trip.getDriver().getName(),
                trip.getWeight(),
                trip.getPlannedDistance(),
                trip.getLifecycle(),
                trip.getFinalOdometer(),
                trip.getFuelConsumed(),
                trip.getRevenue(),
                trip.getDispatchedAt(),
                trip.getCompletedAt(),
                eta,
                trip.getOriginLat(),
                trip.getOriginLon(),
                trip.getDestinationLat(),
                trip.getDestinationLon()
        );
    }

    private static String displayName(String regId, String model) {
        if (regId == null) {
            return model;
        }
        return model == null ? regId : regId + " · " + model;
    }
}
