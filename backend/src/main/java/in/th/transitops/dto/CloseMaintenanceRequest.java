package in.th.transitops.dto;

import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CloseMaintenanceRequest(
        @PositiveOrZero(message = "Cost must be zero or positive") BigDecimal cost
) {
}
