package in.th.transitops.service;

import in.th.transitops.dto.CloseMaintenanceRequest;
import in.th.transitops.dto.MaintenanceRequest;
import in.th.transitops.dto.MaintenanceResponse;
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
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
@Validated
@RequiredArgsConstructor
public class MaintenanceService {

    private static final String RESOURCE = "Maintenance";

    private final MaintenanceLogRepository maintenanceLogRepository;
    private final VehicleRepository vehicleRepository;

    public List<MaintenanceResponse> findAll(String search) {
        Specification<MaintenanceLog> spec = (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + search.toLowerCase() + "%";
            Join<MaintenanceLog, Vehicle> vehicle = root.join("vehicle", JoinType.LEFT);
            return cb.or(
                    cb.like(cb.lower(root.get("description").as(String.class)), like),
                    cb.like(cb.lower(vehicle.get("regId").as(String.class)), like),
                    cb.like(cb.lower(vehicle.get("model").as(String.class)), like)
            );
        };
        return maintenanceLogRepository.findAll(spec).stream()
                .map(MaintenanceResponse::fromEntity)
                .toList();
    }

    public MaintenanceResponse get(long id) {
        return MaintenanceResponse.fromEntity(findEntity(id));
    }

    @Transactional
    public MaintenanceResponse create(@Valid MaintenanceRequest request) {
        Vehicle vehicle = vehicleRepository.findByIdForUpdate(request.vehicleId())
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

    @Transactional
    public MaintenanceResponse update(long id, @Valid MaintenanceRequest request) {
        MaintenanceLog log = findEntity(id);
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

    @Transactional
    public MaintenanceResponse close(long id, CloseMaintenanceRequest request) {
        MaintenanceLog log = maintenanceLogRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
        if (log.getStatus() == MaintenanceStatus.COMPLETED) {
            throw new ConflictException("Maintenance record is already closed");
        }

        if (request != null && request.cost() != null) {
            log.setCost(request.cost());
        }
        log.setStatus(MaintenanceStatus.COMPLETED);
        log.setClosedAt(Instant.now());

        Vehicle vehicle = vehicleRepository.findByIdForUpdate(log.getVehicle().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", log.getVehicle().getId()));
        if (vehicle.getStatus() != VehicleStatus.RETIRED) {
            vehicle.setStatus(VehicleStatus.AVAILABLE);
            vehicleRepository.save(vehicle);
        }
        return MaintenanceResponse.fromEntity(maintenanceLogRepository.save(log));
    }

    @Transactional
    public void delete(long id) {
        MaintenanceLog log = findEntity(id);
        if (log.getStatus() == MaintenanceStatus.IN_SHOP) {
            vehicleRepository.findByIdForUpdate(log.getVehicle().getId()).ifPresent(vehicle -> {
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

    private MaintenanceLog findEntity(long id) {
        return maintenanceLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
