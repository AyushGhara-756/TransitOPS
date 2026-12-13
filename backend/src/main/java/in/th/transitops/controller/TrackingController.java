package in.th.transitops.controller;

import in.th.transitops.dto.LocationUpdateRequest;
import in.th.transitops.dto.TrackingHistoryPointResponse;
import in.th.transitops.dto.TrackingSnapshotResponse;
import in.th.transitops.service.TrackingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/tracking")
@RequiredArgsConstructor
class TrackingController {

    private final TrackingService trackingService;

    @PostMapping("/locations")
    public ResponseEntity<TrackingSnapshotResponse> ingestLocation(@Valid @RequestBody LocationUpdateRequest request) {
        return ResponseEntity.ok(trackingService.processLocationUpdate(request));
    }

    @GetMapping("/active")
    public ResponseEntity<List<TrackingSnapshotResponse>> activeVehicles() {
        return ResponseEntity.ok(trackingService.getActiveCompanyTracking());
    }

    @GetMapping("/vehicles/{vehicleId}")
    public ResponseEntity<TrackingSnapshotResponse> getVehicleTracking(@PathVariable long vehicleId) {
        return ResponseEntity.ok(trackingService.getVehicleTracking(vehicleId));
    }

    @GetMapping("/trips/{tripId}")
    public ResponseEntity<TrackingSnapshotResponse> getTripTracking(@PathVariable long tripId) {
        return ResponseEntity.ok(trackingService.getTripTracking(tripId));
    }

    @GetMapping("/trips/{tripId}/history")
    public ResponseEntity<List<TrackingHistoryPointResponse>> getTripHistory(@PathVariable long tripId) {
        return ResponseEntity.ok(trackingService.getTripHistory(tripId));
    }
}
