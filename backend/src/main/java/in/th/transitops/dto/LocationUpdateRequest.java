package in.th.transitops.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

public record LocationUpdateRequest(
        @NotNull(message = "Vehicle ID is required")
        @Positive(message = "Vehicle ID must be positive")
        Long vehicleId,

        @NotNull(message = "Latitude is required")
        @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
        Double latitude,

        @NotNull(message = "Longitude is required")
        @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
        Double longitude,

        @NotNull(message = "Speed is required")
        @PositiveOrZero(message = "Speed must be zero or positive")
        Double speed,

        @NotNull(message = "GPS timestamp is required")
        Instant timestamp,

        @DecimalMin(value = "0.0", message = "Heading must be between 0 and 360")
        @DecimalMax(value = "360.0", message = "Heading must be between 0 and 360")
        Double heading,

        Boolean ignitionStatus
) {
}
