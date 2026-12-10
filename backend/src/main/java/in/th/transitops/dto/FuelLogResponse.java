package in.th.transitops.dto;

import in.th.transitops.entity.FuelLog;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FuelLogResponse(
        long id,
        long vehicleId,
        String vehicleName,
        LocalDate date,
        BigDecimal liters,
        BigDecimal cost,
        BigDecimal odometer
) {
    public static FuelLogResponse fromEntity(FuelLog log) {
        return new FuelLogResponse(
                log.getId(),
                log.getVehicle().getId(),
                log.getVehicle().getRegId() + " · " + log.getVehicle().getModel(),
                log.getDate(),
                log.getLiters(),
                log.getCost(),
                log.getOdometer()
        );
    }
}
