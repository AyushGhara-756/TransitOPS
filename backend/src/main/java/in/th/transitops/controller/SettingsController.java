package in.th.transitops.controller;

import in.th.transitops.dto.RbacMatrixRow;
import in.th.transitops.dto.SettingsRequest;
import in.th.transitops.dto.SettingsResponse;
import in.th.transitops.service.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/settings")
@RequiredArgsConstructor
class SettingsController {

    private final SettingsService settingsService;

    @GetMapping
    public ResponseEntity<SettingsResponse> getSettings() {
        return ResponseEntity.ok(settingsService.getSettings());
    }

    @PatchMapping
    public ResponseEntity<SettingsResponse> updateSettings(@RequestBody SettingsRequest request) {
        return ResponseEntity.ok(settingsService.updateSettings(request));
    }

    @GetMapping("/rbac-matrix")
    public ResponseEntity<List<RbacMatrixRow>> getRbacMatrix() {
        return ResponseEntity.ok(settingsService.getRbacMatrix());
    }

    @PatchMapping("/rbac-matrix")
    public ResponseEntity<List<RbacMatrixRow>> updateRbacMatrix(@RequestBody List<RbacMatrixRow> matrix) {
        return ResponseEntity.ok(settingsService.updateRbacMatrix(matrix));
    }
}
