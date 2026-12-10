package in.th.transitops.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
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
        BigDecimal plannedDistance
) {
}
