package in.th.transitops.controller;

import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.SearchResponse;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.dto.VehicleResponse;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.utils.ResourceSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/search")
@RequiredArgsConstructor
class SearchController {

    private static final int LIMIT = 5;

    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final TripRepository tripRepository;

    @GetMapping
    public ResponseEntity<SearchResponse> search(@RequestParam(name = "q", required = false) String query) {
        if (query == null || query.isBlank()) {
            return ResponseEntity.ok(new SearchResponse(List.of(), List.of(), List.of()));
        }
        PageRequest limit = PageRequest.of(0, LIMIT);

        Specification<Vehicle> vehicleSpec = ResourceSpecs.search(query, "model", "type", "regId", "region");
        Specification<Driver> driverSpec = ResourceSpecs.search(query, "name", "licenseNo");
        Specification<Trip> tripSpec = ResourceSpecs.search(query, "source", "destination");

        List<VehicleResponse> vehicles = vehicleRepository.findAll(vehicleSpec, limit).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
        List<DriverResponse> drivers = driverRepository.findAll(driverSpec, limit).stream()
                .map(DriverResponse::fromEntity)
                .toList();
        List<TripResponse> trips = tripRepository.findAll(tripSpec, limit).stream()
                .map(TripResponse::fromEntity)
                .toList();

        return ResponseEntity.ok(new SearchResponse(vehicles, drivers, trips));
    }
}
