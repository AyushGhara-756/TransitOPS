package in.th.transitops.dto;

import java.math.BigDecimal;

public record ExpenseSummaryResponse(
        BigDecimal totalOperationalCost
) {
}
