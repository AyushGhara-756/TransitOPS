package in.th.transitops.dto;

import java.math.BigDecimal;

public record VehicleCostResponse(
        long vehicleId,
        String regId,
        String model,
        BigDecimal fuelCost,
        BigDecimal maintenanceCost,
        BigDecimal totalOperationalCost
) {
}
