package in.th.transitops.dto;

import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CompleteTripRequest(
        @PositiveOrZero(message = "Final odometer must be zero or positive")
        BigDecimal finalOdometer,

        @PositiveOrZero(message = "Fuel consumed must be zero or positive")
        BigDecimal fuelConsumed,

        @PositiveOrZero(message = "Revenue must be zero or positive")
        BigDecimal revenue
) {
}
