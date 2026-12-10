package in.th.transitops.controller;

import in.th.transitops.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/regions")
@RequiredArgsConstructor
class RegionController {

    private final VehicleService vehicleService;

    @GetMapping
    public ResponseEntity<List<String>> regions() {
        return ResponseEntity.ok(vehicleService.getRegions());
    }
}
