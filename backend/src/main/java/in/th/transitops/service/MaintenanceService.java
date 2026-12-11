package in.th.transitops.service;

import in.th.transitops.dto.CloseMaintenanceRequest;
import in.th.transitops.dto.MaintenanceRequest;
import in.th.transitops.dto.MaintenanceResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.MaintenanceStatus;
import in.th.transitops.enums.ServiceType;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.MaintenanceLogRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

@Service
@Validated
@RequiredArgsConstructor
public class MaintenanceService {

    private static final String RESOURCE = "Maintenance";

    private final MaintenanceLogRepository maintenanceLogRepository;
    private final VehicleRepository vehicleRepository;
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;

    public List<MaintenanceResponse> findAll(String search) {
        long companyId = tenantContext.currentCompanyId();
        if (search == null || search.isBlank()) {
            return maintenanceLogRepository.findByCompanyId(companyId).stream()
                    .map(MaintenanceResponse::fromEntity)
                    .toList();
        }
        List<Long> matchingVehicleIds = mongoTemplate.find(
                        ResourceSpecs.buildQuery(
                                ResourceSpecs.hasCompany(companyId),
                                ResourceSpecs.search(search, "regId", "model")
                        ),
                        Vehicle.class
                ).stream()
                .map(Vehicle::getId)
                .toList();

        Criteria descMatch = Criteria.where("description").regex(Pattern.quote(search.trim()), "i");
        Criteria searchCriteria = matchingVehicleIds.isEmpty()
                ? descMatch
                : new Criteria().orOperator(descMatch, Criteria.where("vehicleId").in(matchingVehicleIds));

        Query query = ResourceSpecs.buildQuery(ResourceSpecs.hasCompany(companyId), searchCriteria);
        return mongoTemplate.find(query, MaintenanceLog.class).stream()
                .map(MaintenanceResponse::fromEntity)
                .toList();
    }

    public MaintenanceResponse get(long id) {
        return MaintenanceResponse.fromEntity(findEntity(id, tenantContext.currentCompanyId()));
    }

    public MaintenanceResponse create(@Valid MaintenanceRequest request) {
        Company company = tenantContext.currentCompany();
        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(request.vehicleId(), company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", request.vehicleId()));
        if (vehicle.getStatus() == VehicleStatus.RETIRED) {
            throw new ConflictException("A retired vehicle cannot be sent to maintenance");
        }
        if (vehicle.getStatus() == VehicleStatus.ON_TRIP) {
            throw new ConflictException("A vehicle on a trip cannot be sent to maintenance");
        }
        if (request.status() == MaintenanceStatus.COMPLETED) {
            throw new BadRequestException("New maintenance records cannot be created as Completed; close an active record instead");
        }

        MaintenanceStatus targetStatus = request.status() == MaintenanceStatus.SCHEDULED
                ? MaintenanceStatus.SCHEDULED
                : MaintenanceStatus.IN_SHOP;

        MaintenanceLog log = new MaintenanceLog();
        log.setCompany(company);
        log.setVehicle(vehicle);
        log.setServiceType(request.serviceType());
        log.setDescription(request.description());
        log.setCost(request.cost() == null ? BigDecimal.ZERO : request.cost());
        log.setScheduledDate(request.scheduledDate());
        log.setStatus(targetStatus);
        if (targetStatus == MaintenanceStatus.IN_SHOP) {
            log.setOpenedAt(Instant.now());
            vehicle.setStatus(VehicleStatus.IN_SHOP);
            vehicleRepository.save(vehicle);
        }
        return MaintenanceResponse.fromEntity(maintenanceLogRepository.save(log));
    }

    public MaintenanceResponse update(long id, @Valid MaintenanceRequest request) {
        long companyId = tenantContext.currentCompanyId();
        MaintenanceLog log = findEntity(id, companyId);
        if (log.getStatus() == MaintenanceStatus.COMPLETED) {
            throw new ConflictException("Completed maintenance records cannot be updated");
        }
        log.setServiceType(request.serviceType());
        log.setDescription(request.description());
        if (request.cost() != null) {
            log.setCost(request.cost());
        }
        log.setScheduledDate(request.scheduledDate());
        return MaintenanceResponse.fromEntity(maintenanceLogRepository.save(log));
    }

    public MaintenanceResponse close(long id, CloseMaintenanceRequest request) {
        long companyId = tenantContext.currentCompanyId();
        MaintenanceLog log = findEntity(id, companyId);
        if (log.getStatus() == MaintenanceStatus.COMPLETED) {
            throw new ConflictException("Maintenance record is already closed");
        }

        if (request != null && request.cost() != null) {
            log.setCost(request.cost());
        }
        log.setStatus(MaintenanceStatus.COMPLETED);
        log.setClosedAt(Instant.now());

        Vehicle vehicle = vehicleRepository.findByIdAndCompanyId(log.getVehicle().getId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", log.getVehicle().getId()));
        if (vehicle.getStatus() != VehicleStatus.RETIRED) {
            vehicle.setStatus(VehicleStatus.AVAILABLE);
            vehicleRepository.save(vehicle);
        }
        return MaintenanceResponse.fromEntity(maintenanceLogRepository.save(log));
    }

    public void delete(long id) {
        long companyId = tenantContext.currentCompanyId();
        MaintenanceLog log = findEntity(id, companyId);
        if (log.getStatus() == MaintenanceStatus.IN_SHOP) {
            vehicleRepository.findByIdAndCompanyId(log.getVehicle().getId(), companyId)
                    .ifPresent(vehicle -> {
                        if (vehicle.getStatus() != VehicleStatus.RETIRED) {
                            vehicle.setStatus(VehicleStatus.AVAILABLE);
                            vehicleRepository.save(vehicle);
                        }
                    });
        }
        maintenanceLogRepository.delete(log);
    }

    public List<ServiceType> serviceTypes() {
        return List.of(ServiceType.values());
    }

    private MaintenanceLog findEntity(long id, long companyId) {
        return maintenanceLogRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
