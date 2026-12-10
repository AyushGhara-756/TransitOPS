package in.th.transitops.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FuelLogRequest(
        @NotNull(message = "Vehicle id is required") Long vehicleId,
        @NotNull(message = "Date is required") LocalDate date,
        @NotNull(message = "Liters are required")
        @Positive(message = "Liters must be positive") BigDecimal liters,
        @NotNull(message = "Cost is required")
        @PositiveOrZero(message = "Cost must be zero or positive") BigDecimal cost,
        @PositiveOrZero(message = "Odometer must be zero or positive") BigDecimal odometer
) {
}
