package in.th.transitops.controller;

import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.SearchResponse;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.dto.VehicleResponse;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.ResourceSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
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

    private final MongoTemplate mongoTemplate;
    private final TenantContext tenantContext;

    @GetMapping
    public ResponseEntity<SearchResponse> search(@RequestParam(name = "q", required = false) String query) {
        if (query == null || query.isBlank()) {
            return ResponseEntity.ok(new SearchResponse(List.of(), List.of(), List.of()));
        }
        long companyId = tenantContext.currentCompanyId();
        PageRequest limit = PageRequest.of(0, LIMIT);

        Query vehicleQuery = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(companyId),
                ResourceSpecs.search(query, "model", "type", "regId", "region")
        ).with(limit);
        Query driverQuery = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(companyId),
                ResourceSpecs.search(query, "name", "licenseNo")
        ).with(limit);
        Query tripQuery = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(companyId),
                ResourceSpecs.search(query, "source", "destination")
        ).with(limit);

        List<VehicleResponse> vehicles = mongoTemplate.find(vehicleQuery, Vehicle.class).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
        List<DriverResponse> drivers = mongoTemplate.find(driverQuery, Driver.class).stream()
                .map(DriverResponse::fromEntity)
                .toList();
        List<TripResponse> trips = mongoTemplate.find(tripQuery, Trip.class).stream()
                .map(TripResponse::fromEntity)
                .toList();

        return ResponseEntity.ok(new SearchResponse(vehicles, drivers, trips));
    }
}
