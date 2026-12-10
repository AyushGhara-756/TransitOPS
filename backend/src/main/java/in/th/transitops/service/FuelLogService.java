package in.th.transitops.service;

import in.th.transitops.dto.FuelLogRequest;
import in.th.transitops.dto.FuelLogResponse;
import in.th.transitops.entity.FuelLog;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.FuelLogRepository;
import in.th.transitops.repos.VehicleRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
@Validated
@RequiredArgsConstructor
public class FuelLogService {

    private static final String RESOURCE = "Fuel log";
    private static final Set<String> SORTABLE = Set.of("date", "liters", "cost", "id");

    private final FuelLogRepository fuelLogRepository;
    private final VehicleRepository vehicleRepository;

    public List<FuelLogResponse> findAll(String search, String sortBy, String sortOrder) {
        Specification<FuelLog> spec = (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + search.toLowerCase() + "%";
            Join<FuelLog, Vehicle> vehicle = root.join("vehicle", JoinType.LEFT);
            return cb.or(
                    cb.like(cb.lower(vehicle.get("regId").as(String.class)), like),
                    cb.like(cb.lower(vehicle.get("model").as(String.class)), like)
            );
        };
        Sort sort = buildSort(sortBy, sortOrder);
        return fuelLogRepository.findAll(spec, sort).stream()
                .map(FuelLogResponse::fromEntity)
                .toList();
    }

    public FuelLogResponse get(long id) {
        return FuelLogResponse.fromEntity(findEntity(id));
    }

    @Transactional
    public FuelLogResponse create(@Valid FuelLogRequest request) {
        Vehicle vehicle = getVehicle(request.vehicleId());
        FuelLog log = new FuelLog();
        apply(log, vehicle, request);
        return FuelLogResponse.fromEntity(fuelLogRepository.save(log));
    }

    @Transactional
    public FuelLogResponse update(long id, @Valid FuelLogRequest request) {
        FuelLog log = findEntity(id);
        Vehicle vehicle = getVehicle(request.vehicleId());
        apply(log, vehicle, request);
        return FuelLogResponse.fromEntity(fuelLogRepository.save(log));
    }

    @Transactional
    public void delete(long id) {
        fuelLogRepository.delete(findEntity(id));
    }

    public BigDecimal totalFuelCost() {
        return fuelLogRepository.sumCost();
    }

    private void apply(FuelLog log, Vehicle vehicle, FuelLogRequest request) {
        log.setVehicle(vehicle);
        log.setDate(request.date());
        log.setLiters(request.liters());
        log.setCost(request.cost() == null ? BigDecimal.ZERO : request.cost());
        log.setOdometer(request.odometer());
    }

    private Vehicle getVehicle(long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    private FuelLog findEntity(long id) {
        return fuelLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private Sort buildSort(String sortBy, String sortOrder) {
        String property = (sortBy != null && SORTABLE.contains(sortBy)) ? sortBy : "date";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortOrder) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
