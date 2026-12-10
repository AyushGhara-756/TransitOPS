package in.th.transitops.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import in.th.transitops.enums.MaintenanceStatus;
import in.th.transitops.enums.ServiceType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MaintenanceRequest(
        @NotNull(message = "Vehicle id is required") Long vehicleId,
        @NotNull(message = "Service type is required") ServiceType serviceType,
        String description,
        @PositiveOrZero(message = "Cost must be zero or positive") BigDecimal cost,
        @JsonAlias("date") LocalDate scheduledDate,
        MaintenanceStatus status
) {
    public MaintenanceRequest(
            Long vehicleId,
            ServiceType serviceType,
            String description,
            BigDecimal cost,
            LocalDate scheduledDate
    ) {
        this(vehicleId, serviceType, description, cost, scheduledDate, null);
    }
}
