package in.th.transitops.service;

import in.th.transitops.dto.DashboardResponse;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.ResourceSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final TripRepository tripRepository;
    private final DriverRepository driverRepository;
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;

    public DashboardResponse summary(String vehicleType, String status, String region) {
        long companyId = tenantContext.currentCompanyId();
        Query query = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(companyId),
                ResourceSpecs.equalsIfPresent("type", blankToNull(vehicleType)),
                ResourceSpecs.equalsIfPresent("region", blankToNull(region)),
                ResourceSpecs.equalsIfPresent("status", parseStatus(status))
        );

        List<Vehicle> vehicles = mongoTemplate.find(query, Vehicle.class);
        Set<Long> vehicleIds = vehicles.stream().map(Vehicle::getId).collect(Collectors.toSet());
        boolean filtered = blankToNull(vehicleType) != null
                || blankToNull(status) != null
                || blankToNull(region) != null;

        List<Trip> dispatched = tripRepository.findByCompanyIdAndLifecycle(companyId, TripLifecycle.DISPATCHED);
        List<Trip> drafts = tripRepository.findByCompanyIdAndLifecycle(companyId, TripLifecycle.DRAFT);
        if (filtered) {
            dispatched = dispatched.stream()
                    .filter(trip -> vehicleIds.contains(trip.getVehicle().getId()))
                    .toList();
            drafts = drafts.stream()
                    .filter(trip -> vehicleIds.contains(trip.getVehicle().getId()))
                    .toList();
        }

        long activeVehicles = count(vehicles, VehicleStatus.ON_TRIP);
        long availableVehicles = count(vehicles, VehicleStatus.AVAILABLE);
        long vehiclesInMaintenance = count(vehicles, VehicleStatus.IN_SHOP);
        long driversOnDuty = driverRepository.countByCompanyIdAndStatus(companyId, DriverStatus.ON_TRIP);

        double utilization = vehicles.isEmpty()
                ? 0.0
                : BigDecimal.valueOf(activeVehicles)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(vehicles.size()), 2, RoundingMode.HALF_UP)
                        .doubleValue();

        Map<String, Long> breakdown = new LinkedHashMap<>();
        for (VehicleStatus vehicleStatus : VehicleStatus.values()) {
            breakdown.put(displayStatus(vehicleStatus), count(vehicles, vehicleStatus));
        }

        return new DashboardResponse(
                activeVehicles,
                availableVehicles,
                vehiclesInMaintenance,
                dispatched.size(),
                drafts.size(),
                driversOnDuty,
                utilization,
                breakdown
        );
    }

    private long count(List<Vehicle> vehicles, VehicleStatus status) {
        return vehicles.stream().filter(vehicle -> vehicle.getStatus() == status).count();
    }

    private String displayStatus(VehicleStatus status) {
        return switch (status) {
            case AVAILABLE -> "Available";
            case ON_TRIP -> "On Trip";
            case IN_SHOP -> "In Shop";
            case RETIRED -> "Retired";
        };
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private VehicleStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String key = status.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        try {
            return VehicleStatus.valueOf(key);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown vehicle status: " + status);
        }
    }
}
