package in.th.transitops.dto;

import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;

import java.math.BigDecimal;

public record VehicleResponse(
        long id,
        String model,
        String type,
        BigDecimal maxLoad,
        BigDecimal odometer,
        BigDecimal acquisitionCost,
        VehicleStatus status,
        String region,
        String regId
) {

    public static VehicleResponse fromEntity(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getModel(),
                vehicle.getType(),
                vehicle.getMaxLoad(),
                vehicle.getOdometer(),
                vehicle.getAcquisitionCost(),
                vehicle.getStatus(),
                vehicle.getRegion(),
                vehicle.getRegId()
        );
    }
}
