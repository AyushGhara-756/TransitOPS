package in.th.transitops.controller;

import in.th.transitops.dto.DashboardResponse;
import in.th.transitops.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping({"/summary", "/"})
    public ResponseEntity<DashboardResponse> summary(
            @RequestParam(required = false) String vehicleType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String region
    ) {
        return ResponseEntity.ok(dashboardService.summary(vehicleType, status, region));
    }
}
