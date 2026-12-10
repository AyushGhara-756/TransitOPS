package in.th.transitops.dto;

import java.util.Map;

public record DashboardResponse(
        long activeVehicles,
        long availableVehicles,
        long vehiclesInMaintenance,
        long activeTrips,
        long pendingTrips,
        long driversOnDuty,
        double fleetUtilizationPct,
        Map<String, Long> vehicleStatusBreakdown
) {
}
