package in.th.transitops.controller;

import in.th.transitops.dto.CloseMaintenanceRequest;
import in.th.transitops.dto.MaintenanceRequest;
import in.th.transitops.dto.MaintenanceResponse;
import in.th.transitops.enums.ServiceType;
import in.th.transitops.service.MaintenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/maintenance")
@RequiredArgsConstructor
class MaintenanceController {

    private final MaintenanceService maintenanceService;

    @GetMapping
    public ResponseEntity<List<MaintenanceResponse>> findAll(
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(maintenanceService.findAll(search));
    }

    @GetMapping("/service-types")
    public ResponseEntity<List<ServiceType>> serviceTypes() {
        return ResponseEntity.ok(maintenanceService.serviceTypes());
    }

    @GetMapping("/{id}")
    public ResponseEntity<MaintenanceResponse> get(@PathVariable long id) {
        return ResponseEntity.ok(maintenanceService.get(id));
    }

    @PostMapping
    public ResponseEntity<MaintenanceResponse> create(@Valid @RequestBody MaintenanceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(maintenanceService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MaintenanceResponse> update(
            @PathVariable long id,
            @Valid @RequestBody MaintenanceRequest request
    ) {
        return ResponseEntity.ok(maintenanceService.update(id, request));
    }

    @PatchMapping("/{id}/close")
    public ResponseEntity<MaintenanceResponse> close(
            @PathVariable long id,
            @Valid @RequestBody(required = false) CloseMaintenanceRequest request
    ) {
        return ResponseEntity.ok(maintenanceService.close(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        maintenanceService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
