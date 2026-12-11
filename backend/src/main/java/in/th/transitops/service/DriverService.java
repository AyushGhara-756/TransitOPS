package in.th.transitops.service;

import in.th.transitops.dto.DriverRequest;
import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.DriverStatusSummary;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.CsvParser;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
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
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;

    public Driver get(long id) {
        return driverRepository.findByIdAndCompanyId(id, tenantContext.currentCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public Driver getForUpdate(long id) {
        return get(id);
    }

    public DriverResponse getById(long id) {
        return toResponse(get(id), tenantContext.currentCompanyId());
    }

    public long countByStatus(DriverStatus status) {
        return driverRepository.countByCompanyIdAndStatus(tenantContext.currentCompanyId(), status);
    }

    public DriverStatusSummary statusSummary() {
        long companyId = tenantContext.currentCompanyId();
        return new DriverStatusSummary(
                driverRepository.countByCompanyIdAndStatus(companyId, DriverStatus.AVAILABLE),
                driverRepository.countByCompanyIdAndStatus(companyId, DriverStatus.ON_TRIP),
                driverRepository.countByCompanyIdAndStatus(companyId, DriverStatus.OFF_DUTY),
                driverRepository.countByCompanyIdAndStatus(companyId, DriverStatus.SUSPENDED)
        );
    }

    public List<DriverResponse> getByStatus(String status) {
        DriverStatus stat = parseStatus(status);
        if (stat == null) {
            return List.of();
        }
        long companyId = tenantContext.currentCompanyId();
        return driverRepository.findByCompanyIdAndStatus(companyId, stat).stream()
                .map(driver -> toResponse(driver, companyId))
                .toList();
    }

    public PagedModel<DriverResponse> findAll(
            String search,
            String status,
            Boolean licenseValid,
            Pageable pageable
    ) {
        long companyId = tenantContext.currentCompanyId();
        Criteria expiryCriteria = Boolean.TRUE.equals(licenseValid)
                ? Criteria.where("expiry").gte(LocalDate.now())
                : null;
        Query query = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(companyId),
                ResourceSpecs.search(search, "name", "licenseNo"),
                ResourceSpecs.equalsIfPresent("status", parseStatus(status)),
                expiryCriteria
        );
        return new PagedModel<>(ResourceSpecs.findPage(mongoTemplate, query, pageable, Driver.class)
                .map(driver -> toResponse(driver, companyId)));
    }

    private DriverResponse toResponse(Driver driver, long companyId) {
        long total = tripRepository.countByCompanyIdAndDriverId(companyId, driver.getId());
        if (total == 0) {
            return DriverResponse.fromEntity(driver, 100);
        }
        long completed = tripRepository.countByCompanyIdAndDriverIdAndLifecycle(
                companyId, driver.getId(), TripLifecycle.COMPLETED);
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

    public DriverResponse create(@Valid DriverRequest request) {
        Company company = tenantContext.currentCompany();
        assertLicenseAvailable(request.licenseNo(), company.getId(), null);
        Driver driver = request.toEntity();
        driver.setCompany(company);
        return DriverResponse.fromEntity(driverRepository.save(driver));
    }

    public List<Driver> createFromCsv(MultipartFile file) {
        Company company = tenantContext.currentCompany();
        List<Driver> drivers = new CsvParser().extractCsv(file, Driver.class);
        Set<String> seen = new HashSet<>();
        for (Driver driver : drivers) {
            driver.setCompany(company);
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
            assertLicenseAvailable(driver.getLicenseNo(), company.getId(), null);
        }
        return driverRepository.saveAll(drivers);
    }

    public DriverResponse update(long id, @Valid DriverRequest request) {
        long companyId = tenantContext.currentCompanyId();
        Driver driver = get(id);
        if (!Objects.equals(driver.getLicenseNo(), request.licenseNo())) {
            assertLicenseAvailable(request.licenseNo(), companyId, id);
        }
        request.applyTo(driver);
        return toResponse(driverRepository.save(driver), companyId);
    }

    public void delete(long id) {
        Driver driver = get(id);
        if (driver.getStatus() == DriverStatus.ON_TRIP) {
            throw new ConflictException("A driver on a trip cannot be deleted");
        }
        driverRepository.delete(driver);
    }

    private void assertLicenseAvailable(String licenseNo, long companyId, Long excludedId) {
        driverRepository.findByLicenseNoAndCompanyId(licenseNo, companyId)
                .filter(existing -> excludedId == null || existing.getId() != excludedId)
                .ifPresent(existing -> {
                    throw new ConflictException("Driver with license number " + licenseNo + " already exists");
                });
    }
}
