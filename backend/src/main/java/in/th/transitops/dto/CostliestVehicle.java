package in.th.transitops.dto;

import java.math.BigDecimal;

public record CostliestVehicle(
        String vehicleName,
        BigDecimal cost
) {
}
