package in.th.transitops.service;

import in.th.transitops.dto.VehicleRequest;
import in.th.transitops.dto.VehicleResponse;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.utils.CsvParser;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    public Vehicle get(long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public Vehicle getForUpdate(long id) {
        return vehicleRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public List<VehicleResponse> getByStatus(String status) {
        VehicleStatus stat = parseStatus(status);
        if (stat == null) {
            return List.of();
        }
        return vehicleRepository.findByStatus(stat).stream()
                .map(VehicleResponse::fromEntity)
                .toList();
    }

    public long countByStatus(VehicleStatus status) {
        return vehicleRepository.countByStatus(status);
    }

    public List<VehicleResponse> getAll() {
        return vehicleRepository.findAll().stream()
                .map(VehicleResponse::fromEntity)
                .toList();
    }

    public List<String> getTypes() {
        return vehicleRepository.findDistinctTypes();
    }

    public List<String> getRegions() {
        return vehicleRepository.findDistinctRegions();
    }

    public Map<String, Long> statusBreakdown() {
        Map<String, Long> breakdown = new LinkedHashMap<>();
        for (VehicleStatus status : VehicleStatus.values()) {
            breakdown.put(displayStatus(status), vehicleRepository.countByStatus(status));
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
        Specification<Vehicle> spec = Specification
                .where(ResourceSpecs.<Vehicle>search(search, "model", "type", "regId", "region"))
                .and(ResourceSpecs.<Vehicle, String>equals("type", blankToNull(type)))
                .and(ResourceSpecs.<Vehicle, String>equals("region", blankToNull(region)))
                .and(ResourceSpecs.<Vehicle, VehicleStatus>equals("status", parseStatus(status)));

        return new PagedModel<>(vehicleRepository.findAll(spec, pageable)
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

    @Transactional
    public VehicleResponse create(@Valid VehicleRequest request) {
        if (request.status() == VehicleStatus.ON_TRIP) {
            throw new BadRequestException("A vehicle cannot be created as On Trip; create and dispatch a trip instead");
        }
        assertRegIdAvailable(request.regId(), null);
        return VehicleResponse.fromEntity(vehicleRepository.save(request.toEntity()));
    }

    @Transactional
    public List<Vehicle> createFromCsv(MultipartFile file) {
        List<Vehicle> vehicles = new CsvParser().extractCsv(file, Vehicle.class);
        Set<String> seen = new HashSet<>();
        for (Vehicle vehicle : vehicles) {
            validateImportedVehicle(vehicle);
            if (!seen.add(vehicle.getRegId())) {
                throw new ConflictException(
                        "Vehicle with registration id " + vehicle.getRegId() + " appears more than once in the CSV");
            }
            assertRegIdAvailable(vehicle.getRegId(), null);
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

    @Transactional
    public VehicleResponse update(long id, @Valid VehicleRequest request) {
        Vehicle vehicle = findEntity(id);
        if (!Objects.equals(vehicle.getRegId(), request.regId())) {
            assertRegIdAvailable(request.regId(), id);
        }
        if (request.status() == VehicleStatus.ON_TRIP && vehicle.getStatus() != VehicleStatus.ON_TRIP) {
            throw new BadRequestException("On Trip status is managed by trip dispatch; use the dispatch endpoint");
        }
        request.applyTo(vehicle);
        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleResponse retire(long id) {
        Vehicle vehicle = getForUpdate(id);
        if (vehicle.getStatus() == VehicleStatus.ON_TRIP) {
            throw new ConflictException("A vehicle on a trip cannot be retired");
        }
        vehicle.setStatus(VehicleStatus.RETIRED);
        return VehicleResponse.fromEntity(vehicleRepository.save(vehicle));
    }

    @Transactional
    public void delete(long id) {
        Vehicle vehicle = findEntity(id);
        if (vehicle.getStatus() == VehicleStatus.ON_TRIP) {
            throw new ConflictException("A vehicle on a trip cannot be deleted");
        }
        vehicleRepository.deleteById(id);
    }

    private void assertRegIdAvailable(String regId, Long excludedId) {
        vehicleRepository.findByRegId(regId)
                .filter(existing -> excludedId == null || existing.getId() != excludedId)
                .ifPresent(existing -> {
                    throw new ConflictException("Vehicle with registration id " + regId + " already exists");
                });
    }

    private Vehicle findEntity(long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
