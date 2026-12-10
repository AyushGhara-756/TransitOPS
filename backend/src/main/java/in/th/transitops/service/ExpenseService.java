package in.th.transitops.service;

import in.th.transitops.dto.ExpenseRequest;
import in.th.transitops.dto.ExpenseResponse;
import in.th.transitops.dto.ExpenseSummaryResponse;
import in.th.transitops.entity.Expense;
import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.ExpenseRepository;
import in.th.transitops.repos.FuelLogRepository;
import in.th.transitops.repos.MaintenanceLogRepository;
import in.th.transitops.repos.TripRepository;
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
public class ExpenseService {

    private static final String RESOURCE = "Expense";
    private static final Set<String> SORTABLE = Set.of("date", "amount", "id");

    private final ExpenseRepository expenseRepository;
    private final VehicleRepository vehicleRepository;
    private final TripRepository tripRepository;
    private final MaintenanceLogRepository maintenanceLogRepository;
    private final FuelLogRepository fuelLogRepository;

    public List<ExpenseResponse> findAll(String search, String sortBy, String sortOrder) {
        Specification<Expense> spec = (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }
            String like = "%" + search.toLowerCase() + "%";
            Join<Expense, Vehicle> vehicle = root.join("vehicle", JoinType.LEFT);
            return cb.or(
                    cb.like(cb.lower(root.get("description").as(String.class)), like),
                    cb.like(cb.lower(vehicle.get("regId").as(String.class)), like),
                    cb.like(cb.lower(vehicle.get("model").as(String.class)), like)
            );
        };
        Sort sort = buildSort(sortBy, sortOrder);
        return expenseRepository.findAll(spec, sort).stream()
                .map(ExpenseResponse::fromEntity)
                .toList();
    }

    public ExpenseResponse get(long id) {
        return ExpenseResponse.fromEntity(findEntity(id));
    }

    @Transactional
    public ExpenseResponse create(@Valid ExpenseRequest request) {
        Expense expense = new Expense();
        apply(expense, request);
        return ExpenseResponse.fromEntity(expenseRepository.save(expense));
    }

    @Transactional
    public ExpenseResponse update(long id, @Valid ExpenseRequest request) {
        Expense expense = findEntity(id);
        apply(expense, request);
        return ExpenseResponse.fromEntity(expenseRepository.save(expense));
    }

    @Transactional
    public void delete(long id) {
        expenseRepository.delete(findEntity(id));
    }

    public ExpenseSummaryResponse summary(Long vehicleId) {
        BigDecimal total;
        if (vehicleId == null) {
            total = fuelLogRepository.sumCost().add(maintenanceLogRepository.sumCost());
        } else {
            if (!vehicleRepository.existsById(vehicleId)) {
                throw new ResourceNotFoundException("Vehicle", vehicleId);
            }
            total = fuelLogRepository.sumCostByVehicle(vehicleId)
                    .add(maintenanceLogRepository.sumCostByVehicle(vehicleId));
        }
        return new ExpenseSummaryResponse(total);
    }

    private void apply(Expense expense, ExpenseRequest request) {
        Vehicle vehicle = request.vehicleId() == null ? null : getVehicle(request.vehicleId());
        Trip trip = request.tripId() == null ? null : getTrip(request.tripId());
        MaintenanceLog maintenanceLog = request.maintenanceLogId() == null
                ? null
                : getMaintenance(request.maintenanceLogId());

        if (vehicle == null && maintenanceLog != null) {
            vehicle = maintenanceLog.getVehicle();
        }
        expense.setVehicle(vehicle);
        expense.setTrip(trip);
        expense.setMaintenanceLog(maintenanceLog);
        expense.setType(request.type());
        expense.setAmount(request.amount());
        expense.setDate(request.date());
        expense.setDescription(request.description());
    }

    private Vehicle getVehicle(long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    private Trip getTrip(long id) {
        return tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", id));
    }

    private MaintenanceLog getMaintenance(long id) {
        return maintenanceLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance", id));
    }

    private Expense findEntity(long id) {
        return expenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private Sort buildSort(String sortBy, String sortOrder) {
        String property = (sortBy != null && SORTABLE.contains(sortBy)) ? sortBy : "date";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortOrder) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
