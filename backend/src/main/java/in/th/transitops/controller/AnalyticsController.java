package in.th.transitops.controller;

import in.th.transitops.dto.AnalyticsKpisResponse;
import in.th.transitops.dto.CostliestVehicle;
import in.th.transitops.dto.MonthlyRevenuePoint;
import in.th.transitops.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/kpis")
    public ResponseEntity<AnalyticsKpisResponse> kpis() {
        return ResponseEntity.ok(analyticsService.kpis());
    }

    @GetMapping("/monthly-revenue")
    public ResponseEntity<List<MonthlyRevenuePoint>> monthlyRevenue() {
        return ResponseEntity.ok(analyticsService.monthlyRevenue());
    }

    @GetMapping("/top-costliest-vehicles")
    public ResponseEntity<List<CostliestVehicle>> topCostliestVehicles(
            @RequestParam(defaultValue = "5") int limit
    ) {
        return ResponseEntity.ok(analyticsService.topCostliestVehicles(limit));
    }
}
