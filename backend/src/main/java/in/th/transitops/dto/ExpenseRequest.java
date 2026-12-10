package in.th.transitops.dto;

import in.th.transitops.enums.ExpenseType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
        Long vehicleId,
        Long tripId,
        Long maintenanceLogId,
        @NotNull(message = "Expense type is required") ExpenseType type,
        @NotNull(message = "Amount is required")
        @PositiveOrZero(message = "Amount must be zero or positive") BigDecimal amount,
        @NotNull(message = "Date is required") LocalDate date,
        String description
) {
}
