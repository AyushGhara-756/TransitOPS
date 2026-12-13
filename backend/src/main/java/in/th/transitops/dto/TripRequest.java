package in.th.transitops.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record TripRequest(
        @NotBlank(message = "Source is required")
        String source,

        @NotBlank(message = "Destination is required")
        String destination,

        @NotNull(message = "Vehicle id is required")
        Long vehicleId,

        @NotNull(message = "Driver id is required")
        Long driverId,

        @Positive(message = "Cargo weight must be positive")
        @NotNull(message = "Cargo weight is required")
        @JsonAlias("cargoWeightKg")
        BigDecimal weight,

        @PositiveOrZero(message = "Planned distance must be zero or positive")
        @NotNull(message = "Planned distance is required")
        @JsonAlias("plannedDistanceKm")
        BigDecimal plannedDistance,

        @DecimalMin(value = "-90.0", message = "Origin latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Origin latitude must be between -90 and 90")
        Double originLat,

        @DecimalMin(value = "-180.0", message = "Origin longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Origin longitude must be between -180 and 180")
        Double originLon,

        @DecimalMin(value = "-90.0", message = "Destination latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Destination latitude must be between -90 and 90")
        Double destinationLat,

        @DecimalMin(value = "-180.0", message = "Destination longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Destination longitude must be between -180 and 180")
        Double destinationLon
) {
    public TripRequest(
            String source,
            String destination,
            Long vehicleId,
            Long driverId,
            BigDecimal weight,
            BigDecimal plannedDistance
    ) {
        this(source, destination, vehicleId, driverId, weight, plannedDistance, null, null, null, null);
    }
}
