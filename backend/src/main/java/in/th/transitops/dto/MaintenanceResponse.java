package in.th.transitops.dto;

import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.enums.MaintenanceStatus;
import in.th.transitops.enums.ServiceType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record MaintenanceResponse(
        long id,
        long vehicleId,
        String vehicleName,
        ServiceType serviceType,
        String description,
        BigDecimal cost,
        MaintenanceStatus status,
        LocalDate scheduledDate,
        Instant openedAt,
        Instant closedAt
) {
    public static MaintenanceResponse fromEntity(MaintenanceLog log) {
        return new MaintenanceResponse(
                log.getId(),
                log.getVehicle().getId(),
                log.getVehicle().getRegId() + " · " + log.getVehicle().getModel(),
                log.getServiceType(),
                log.getDescription(),
                log.getCost(),
                log.getStatus(),
                log.getScheduledDate(),
                log.getOpenedAt(),
                log.getClosedAt()
        );
    }
}
