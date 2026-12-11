package in.th.transitops.service;

import in.th.transitops.dto.VehicleRequest;
import in.th.transitops.dto.VehicleResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.CsvParser;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@Validated
@RequiredArgsConstructor
public class VehicleService {

    private static final String RESOURCE = "Vehicle";

    private final VehicleRepository vehicleRepository;
    private final Validator validator;
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;

    public Vehicle get(long id) {
        return vehicleRepository.findByIdAndCompanyId(id, tenantContext.currentCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public Vehicle getForUpdate(long id) {
        return get(id);
    }

    public List<VehicleResponse> getByStatus(String status) {
        VehicleStatus stat = parseStatus(status);
        if (stat == null) {
            return List.of();
        }
        return vehicleRepository.findByCompanyIdAndStatus(tenantContext.currentCompanyId(), stat).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
    }

    public long countByStatus(VehicleStatus status) {
        return vehicleRepository.countByCompanyIdAndStatus(tenantContext.currentCompanyId(), status);
    }

    public List<VehicleResponse> getAll() {
        return vehicleRepository.findByCompanyId(tenantContext.currentCompanyId()).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
    }

    public List<String> getTypes() {
        long companyId = tenantContext.currentCompanyId();
        return vehicleRepository.findByCompanyId(companyId).stream()
                .map(Vehicle::getType)
                .filter(type -> type != null && !type.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    public List<String> getRegions() {
        long companyId = tenantContext.currentCompanyId();
        return vehicleRepository.findByCompanyId(companyId).stream()
                .map(Vehicle::getRegion)
                .filter(region -> region != null && !region.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    public Map<String, Long> statusBreakdown() {
        long companyId = tenantContext.currentCompanyId();
        Map<String, Long> breakdown = new LinkedHashMap<>();
        for (VehicleStatus status : VehicleStatus.values()) {
            breakdown.put(displayStatus(status), vehicleRepository.countByCompanyIdAndStatus(companyId, status));
        }
        return breakdown;
    }

    public PagedModel<VehicleResponse> findAll(
            String search,
            String type,
            String status,
            String region,
            Pageable pageable
    ) {
        Query query = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(tenantContext.currentCompanyId()),
                ResourceSpecs.search(search, "model", "type", "regId", "region"),
                ResourceSpecs.equalsIfPresent("type", blankToNull(type)),
                ResourceSpecs.equalsIfPresent("region", blankToNull(region)),
                ResourceSpecs.equalsIfPresent("status", parseStatus(status))
        );
        return new PagedModel<>(ResourceSpecs.findPage(mongoTemplate, query, pageable, Vehicle.class)
                .map(VehicleResponse::fromEntity));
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

    public VehicleResponse create(@Valid VehicleRequest request) {
        if (request.status() == VehicleStatus.ON_TRIP) {
            throw new BadRequestException("A vehicle cannot be created as On Trip; create and dispatch a trip instead");
        }
        Company company = tenantContext.currentCompany();
        assertRegIdAvailable(request.regId(), company.getId(), null);
        Vehicle vehicle = request.toEntity();
        vehicle.setCompany(company);
        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    public List<Vehicle> createFromCsv(MultipartFile file) {
        Company company = tenantContext.currentCompany();
        List<Vehicle> vehicles = new CsvParser().extractCsv(file, Vehicle.class);
        Set<String> seen = new HashSet<>();
        for (Vehicle vehicle : vehicles) {
            vehicle.setCompany(company);
            validateImportedVehicle(vehicle);
            if (!seen.add(vehicle.getRegId())) {
                throw new ConflictException(
                        "Vehicle with registration id " + vehicle.getRegId() + " appears more than once in the CSV");
            }
            assertRegIdAvailable(vehicle.getRegId(), company.getId(), null);
        }
        return vehicleRepository.saveAll(vehicles);
    }

    private void validateImportedVehicle(Vehicle vehicle) {
        Set<ConstraintViolation<Vehicle>> violations = validator.validate(vehicle);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .findFirst()
                    .orElse("Invalid vehicle row");
            throw new BadRequestException(message);
        }
        if (vehicle.getStatus() == null) {
            vehicle.setStatus(VehicleStatus.AVAILABLE);
        }
        if (vehicle.getMaxLoad() == null) {
            vehicle.setMaxLoad(BigDecimal.ZERO);
        }
        if (vehicle.getOdometer() == null) {
            vehicle.setOdometer(BigDecimal.ZERO);
        }
        if (vehicle.getAcquisitionCost() == null) {
            vehicle.setAcquisitionCost(BigDecimal.ZERO);
        }
    }

    public VehicleResponse update(long id, @Valid VehicleRequest request) {
        long companyId = tenantContext.currentCompanyId();
        Vehicle vehicle = findEntity(id, companyId);
        if (!Objects.equals(vehicle.getRegId(), request.regId())) {
            assertRegIdAvailable(request.regId(), companyId, id);
        }
        if (request.status() == VehicleStatus.ON_TRIP && vehicle.getStatus() != VehicleStatus.ON_TRIP) {
            throw new BadRequestException("On Trip status is managed by trip dispatch; use the dispatch endpoint");
        }
        request.applyTo(vehicle);
        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    public VehicleResponse retire(long id) {
        Vehicle vehicle = getForUpdate(id);
        if (vehicle.getStatus() == VehicleStatus.ON_TRIP) {
            throw new ConflictException("A vehicle on a trip cannot be retired");
        }
        vehicle.setStatus(VehicleStatus.RETIRED);
        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    public void delete(long id) {
        Vehicle vehicle = findEntity(id, tenantContext.currentCompanyId());
        if (vehicle.getStatus() == VehicleStatus.ON_TRIP) {
            throw new ConflictException("A vehicle on a trip cannot be deleted");
        }
        vehicleRepository.delete(vehicle);
    }

    private void assertRegIdAvailable(String regId, long companyId, Long excludedId) {
        vehicleRepository.findByRegIdAndCompanyId(regId, companyId)
                .filter(existing -> excludedId == null || existing.getId() != excludedId)
                .ifPresent(existing -> {
                    throw new ConflictException("Vehicle with registration id " + regId + " already exists");
                });
    }

    private Vehicle findEntity(long id, long companyId) {
        return vehicleRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
