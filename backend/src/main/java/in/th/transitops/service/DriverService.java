package in.th.transitops.service;

import in.th.transitops.dto.DriverRequest;
import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.DriverStatusSummary;
import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.TripRepository;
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

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
@Validated
@RequiredArgsConstructor
public class DriverService {

    private static final String RESOURCE = "Driver";

    private final DriverRepository driverRepository;
    private final TripRepository tripRepository;
    private final Validator validator;

    public Driver get(long id) {
        return driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public Driver getForUpdate(long id) {
        return driverRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public DriverResponse getById(long id) {
        return toResponse(get(id));
    }

    public long countByStatus(DriverStatus status) {
        return driverRepository.countByStatus(status);
    }

    public DriverStatusSummary statusSummary() {
        return new DriverStatusSummary(
                driverRepository.countByStatus(DriverStatus.AVAILABLE),
                driverRepository.countByStatus(DriverStatus.ON_TRIP),
                driverRepository.countByStatus(DriverStatus.OFF_DUTY),
                driverRepository.countByStatus(DriverStatus.SUSPENDED)
        );
    }

    public List<DriverResponse> getByStatus(String status) {
        DriverStatus stat = parseStatus(status);
        if (stat == null) {
            return List.of();
        }
        return driverRepository.findByStatus(stat).stream()
                .map(this::toResponse)
                .toList();
    }

    public PagedModel<DriverResponse> findAll(
            String search,
            String status,
            Boolean licenseValid,
            Pageable pageable
    ) {
        Specification<Driver> spec = Specification
                .where(ResourceSpecs.<Driver>search(search, "name", "licenseNo"))
                .and(ResourceSpecs.<Driver, DriverStatus>equals("status", parseStatus(status)));

        if (Boolean.TRUE.equals(licenseValid)) {
            spec = spec.and((root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("expiry"), LocalDate.now()));
        }
        return new PagedModel<>(driverRepository.findAll(spec, pageable)
                .map(this::toResponse));
    }

    private DriverResponse toResponse(Driver driver) {
        long total = tripRepository.countByDriverId(driver.getId());
        if (total == 0) {
            return DriverResponse.fromEntity(driver, 100);
        }
        long completed = tripRepository.countByDriverIdAndLifecycle(driver.getId(), TripLifecycle.COMPLETED);
        int pct = (int) Math.round((completed * 100.0) / total);
        return DriverResponse.fromEntity(driver, pct);
    }

    private DriverStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String key = status.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        try {
            return DriverStatus.valueOf(key);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown driver status: " + status);
        }
    }

    @Transactional
    public DriverResponse create(@Valid DriverRequest request) {
        assertLicenseAvailable(request.licenseNo(), null);
        return DriverResponse.fromEntity(driverRepository.save(request.toEntity()));
    }

    @Transactional
    public List<Driver> createFromCsv(MultipartFile file) {
        List<Driver> drivers = new CsvParser().extractCsv(file, Driver.class);
        Set<String> seen = new HashSet<>();
        for (Driver driver : drivers) {
            Set<ConstraintViolation<Driver>> violations = validator.validate(driver);
            if (!violations.isEmpty()) {
                String message = violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .findFirst()
                        .orElse("Invalid driver row");
                throw new BadRequestException(message);
            }
            if (driver.getStatus() == null) {
                driver.setStatus(DriverStatus.AVAILABLE);
            }
            if (!seen.add(driver.getLicenseNo())) {
                throw new ConflictException(
                        "Driver with license number " + driver.getLicenseNo() + " appears more than once in the CSV");
            }
            assertLicenseAvailable(driver.getLicenseNo(), null);
        }
        return driverRepository.saveAll(drivers);
    }

    @Transactional
    public DriverResponse update(long id, @Valid DriverRequest request) {
        Driver driver = get(id);
        if (!Objects.equals(driver.getLicenseNo(), request.licenseNo())) {
            assertLicenseAvailable(request.licenseNo(), id);
        }
        request.applyTo(driver);
        return DriverResponse.fromEntity(driverRepository.save(driver));
    }

    @Transactional
    public void delete(long id) {
        Driver driver = get(id);
        if (driver.getStatus() == DriverStatus.ON_TRIP) {
            throw new ConflictException("A driver on a trip cannot be deleted");
        }
        driverRepository.deleteById(id);
    }

    private void assertLicenseAvailable(String licenseNo, Long excludedId) {
        driverRepository.findByLicenseNo(licenseNo)
                .filter(existing -> excludedId == null || existing.getId() != excludedId)
                .ifPresent(existing -> {
                    throw new ConflictException("Driver with license number " + licenseNo + " already exists");
                });
    }
}
