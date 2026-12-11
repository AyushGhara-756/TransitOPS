package in.th.transitops.service;

import in.th.transitops.dto.FuelLogRequest;
import in.th.transitops.dto.FuelLogResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.FuelLog;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.FuelLogRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@Validated
@RequiredArgsConstructor
public class FuelLogService {

    private static final String RESOURCE = "Fuel log";
    private static final Set<String> SORTABLE = Set.of("date", "liters", "cost", "id");

    private final FuelLogRepository fuelLogRepository;
    private final VehicleRepository vehicleRepository;
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;

    public List<FuelLogResponse> findAll(String search, String sortBy, String sortOrder) {
        long companyId = tenantContext.currentCompanyId();
        Criteria vehicleFilter = null;
        if (search != null && !search.isBlank()) {
            List<Long> matchingVehicleIds = mongoTemplate.find(
                            ResourceSpecs.buildQuery(
                                    ResourceSpecs.hasCompany(companyId),
                                    ResourceSpecs.search(search, "regId", "model")
                            ),
                            Vehicle.class
                    ).stream()
                    .map(Vehicle::getId)
                    .toList();
            if (matchingVehicleIds.isEmpty()) {
                return List.of();
            }
            vehicleFilter = Criteria.where("vehicleId").in(matchingVehicleIds);
        }

        Query query = ResourceSpecs.buildQuery(ResourceSpecs.hasCompany(companyId), vehicleFilter)
                .with(buildSort(sortBy, sortOrder));
        return mongoTemplate.find(query, FuelLog.class).stream()
                .map(FuelLogResponse::fromEntity)
                .toList();
    }

    public FuelLogResponse get(long id) {
        return FuelLogResponse.fromEntity(findEntity(id, tenantContext.currentCompanyId()));
    }

    public FuelLogResponse create(@Valid FuelLogRequest request) {
        Company company = tenantContext.currentCompany();
        Vehicle vehicle = getVehicle(request.vehicleId(), company.getId());
        FuelLog log = new FuelLog();
        log.setCompany(company);
        apply(log, vehicle, request);
        return FuelLogResponse.fromEntity(fuelLogRepository.save(log));
    }

    public FuelLogResponse update(long id, @Valid FuelLogRequest request) {
        long companyId = tenantContext.currentCompanyId();
        FuelLog log = findEntity(id, companyId);
        Vehicle vehicle = getVehicle(request.vehicleId(), companyId);
        apply(log, vehicle, request);
        return FuelLogResponse.fromEntity(fuelLogRepository.save(log));
    }

    public void delete(long id) {
        fuelLogRepository.delete(findEntity(id, tenantContext.currentCompanyId()));
    }

    public BigDecimal totalFuelCost() {
        return fuelLogRepository.findByCompanyId(tenantContext.currentCompanyId()).stream()
                .map(FuelLog::getCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void apply(FuelLog log, Vehicle vehicle, FuelLogRequest request) {
        log.setVehicle(vehicle);
        log.setDate(request.date());
        log.setLiters(request.liters());
        log.setCost(request.cost() == null ? BigDecimal.ZERO : request.cost());
        log.setOdometer(request.odometer());
    }

    private Vehicle getVehicle(long id, long companyId) {
        return vehicleRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    private FuelLog findEntity(long id, long companyId) {
        return fuelLogRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private Sort buildSort(String sortBy, String sortOrder) {
        String property = (sortBy != null && SORTABLE.contains(sortBy)) ? sortBy : "date";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortOrder) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
