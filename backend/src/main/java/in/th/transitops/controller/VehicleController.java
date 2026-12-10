package in.th.transitops.controller;

import in.th.transitops.dto.VehicleRequest;
import in.th.transitops.dto.VehicleResponse;
import in.th.transitops.dto.VehicleCostResponse;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.service.AnalyticsService;
import in.th.transitops.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/vehicles")
@RequiredArgsConstructor
class VehicleController {

    private final VehicleService vehicleService;
    private final AnalyticsService analyticsService;

    @PostMapping("/add-csv")
    public ResponseEntity<Boolean> addVehicleCsv(@RequestPart MultipartFile file) {
        vehicleService.createFromCsv(file);
        return ResponseEntity.ok(true);
    }

    @GetMapping
    public ResponseEntity<PagedModel<VehicleResponse>> getAllVehicles(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String region,
            @PageableDefault(page = 0, size = 10, sort = "id", direction = Sort.Direction.ASC) Pageable page
    ) {
        return ResponseEntity.ok(vehicleService.findAll(search, type, status, region, page));
    }

    @GetMapping("/types")
    public ResponseEntity<List<String>> getVehicleTypes() {
        return ResponseEntity.ok(vehicleService.getTypes());
    }

    @GetMapping("/status-breakdown")
    public ResponseEntity<Map<String, Long>> statusBreakdown() {
        return ResponseEntity.ok(vehicleService.statusBreakdown());
    }

    @GetMapping("/available")
    public ResponseEntity<List<VehicleResponse>> availableVehicles(
            @RequestParam(defaultValue = "Available") String status
    ) {
        return ResponseEntity.ok(vehicleService.getByStatus(status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleResponse> getVehicle(@PathVariable long id) {
        return ResponseEntity.ok(VehicleResponse.fromEntity(vehicleService.get(id)));
    }

    @GetMapping("/{id}/costs")
    public ResponseEntity<VehicleCostResponse> vehicleCosts(@PathVariable long id) {
        return ResponseEntity.ok(analyticsService.vehicleCost(id));
    }

    @PostMapping
    public ResponseEntity<VehicleResponse> createVehicle(@Valid @RequestBody VehicleRequest vehicleRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehicleService.create(vehicleRequest));
    }

    @PutMapping("/{id}")
    public ResponseEntity<VehicleResponse> updateVehicle(
            @PathVariable long id,
            @Valid @RequestBody VehicleRequest vehicleRequest
    ) {
        return ResponseEntity.ok(vehicleService.update(id, vehicleRequest));
    }

    @PostMapping("/{id}/retire")
    public ResponseEntity<VehicleResponse> retireVehicle(@PathVariable long id) {
        return ResponseEntity.ok(vehicleService.retire(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVehicle(@PathVariable long id) {
        vehicleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
