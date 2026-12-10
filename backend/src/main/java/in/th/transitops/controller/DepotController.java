package in.th.transitops.controller;

import in.th.transitops.service.SettingsService;
import in.th.transitops.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/depots")
@RequiredArgsConstructor
class DepotController {

    private final VehicleService vehicleService;
    private final SettingsService settingsService;

    @GetMapping
    public ResponseEntity<List<String>> depots() {
        Set<String> depots = new LinkedHashSet<>();
        String configuredDepot = settingsService.getSettings().depotName();
        if (configuredDepot != null && !configuredDepot.isBlank()) {
            depots.add(configuredDepot);
        }
        depots.addAll(vehicleService.getRegions());
        if (depots.isEmpty()) {
            depots.add("Central Depot");
        }
        return ResponseEntity.ok(new ArrayList<>(depots));
    }
}
