package in.th.transitops.dto;

import java.math.BigDecimal;

public record AnalyticsKpisResponse(
        BigDecimal fuelEfficiencyKmPerL,
        BigDecimal fleetUtilizationPct,
        BigDecimal operationalCost,
        BigDecimal vehicleRoiPct
) {
}
