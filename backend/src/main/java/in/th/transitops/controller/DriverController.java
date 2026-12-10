package in.th.transitops.controller;

import in.th.transitops.dto.DriverRequest;
import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.DriverStatusSummary;
import in.th.transitops.dto.ReminderResponse;
import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.service.DriverService;
import in.th.transitops.service.LicenseReminderService;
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

@RestController
@RequestMapping("/drivers")
@RequiredArgsConstructor
class DriverController {

    private final DriverService driverService;
    private final LicenseReminderService licenseReminderService;

    @GetMapping
    public ResponseEntity<PagedModel<DriverResponse>> findAllDrivers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean licenseValid,
            @PageableDefault(page = 0, size = 10, sort = "id", direction = Sort.Direction.ASC) Pageable page
    ) {
        return ResponseEntity.ok(driverService.findAll(search, status, licenseValid, page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DriverResponse> findDriver(@PathVariable long id) {
        return ResponseEntity.ok(driverService.getById(id));
    }

    @GetMapping("/available")
    public ResponseEntity<List<DriverResponse>> availableDrivers() {
        return ResponseEntity.ok(driverService.getByStatus(DriverStatus.AVAILABLE.name()));
    }

    @GetMapping("/status-summary")
    public ResponseEntity<DriverStatusSummary> statusSummary() {
        return ResponseEntity.ok(driverService.statusSummary());
    }

    @GetMapping("/expiring-licenses")
    public ResponseEntity<List<DriverResponse>> expiringLicenses(
            @RequestParam(defaultValue = "30") int days
    ) {
        return ResponseEntity.ok(licenseReminderService.expiringLicenses(days));
    }

    @PostMapping("/license-reminders")
    public ResponseEntity<ReminderResponse> sendLicenseReminders() {
        return ResponseEntity.ok(licenseReminderService.sendNow());
    }

    @PostMapping
    public ResponseEntity<DriverResponse> createDriver(@Valid @RequestBody DriverRequest driverRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(driverService.create(driverRequest));
    }

    @PostMapping("/add-csv")
    public ResponseEntity<Boolean> addDriverCsv(@RequestPart MultipartFile file) {
        List<Driver> saved = driverService.createFromCsv(file);
        return ResponseEntity.ok(saved != null);
    }

    @PutMapping("/{id}")
    public ResponseEntity<DriverResponse> updateDriver(
            @PathVariable long id,
            @Valid @RequestBody DriverRequest request
    ) {
        return ResponseEntity.ok(driverService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDriver(@PathVariable long id) {
        driverService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
