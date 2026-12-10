package in.th.transitops.dto;

import java.math.BigDecimal;

public record MonthlyRevenuePoint(
        String month,
        BigDecimal revenue
) {
}
