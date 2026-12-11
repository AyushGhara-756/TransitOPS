package in.th.transitops.service;

import in.th.transitops.dto.ExpenseRequest;
import in.th.transitops.dto.ExpenseResponse;
import in.th.transitops.dto.ExpenseSummaryResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Expense;
import in.th.transitops.entity.FuelLog;
import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.ExpenseRepository;
import in.th.transitops.repos.FuelLogRepository;
import in.th.transitops.repos.MaintenanceLogRepository;
import in.th.transitops.repos.TripRepository;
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
import java.util.regex.Pattern;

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
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;

    public List<ExpenseResponse> findAll(String search, String sortBy, String sortOrder) {
        long companyId = tenantContext.currentCompanyId();
        Criteria searchCriteria = null;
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
            Criteria descMatch = Criteria.where("description").regex(Pattern.quote(search.trim()), "i");
            searchCriteria = matchingVehicleIds.isEmpty()
                    ? descMatch
                    : new Criteria().orOperator(descMatch, Criteria.where("vehicleId").in(matchingVehicleIds));
        }

        Query query = ResourceSpecs.buildQuery(ResourceSpecs.hasCompany(companyId), searchCriteria)
                .with(buildSort(sortBy, sortOrder));
        return mongoTemplate.find(query, Expense.class).stream()
                .map(ExpenseResponse::fromEntity)
                .toList();
    }

    public ExpenseResponse get(long id) {
        return ExpenseResponse.fromEntity(findEntity(id, tenantContext.currentCompanyId()));
    }

    public ExpenseResponse create(@Valid ExpenseRequest request) {
        Company company = tenantContext.currentCompany();
        Expense expense = new Expense();
        expense.setCompany(company);
        apply(expense, request, company.getId());
        return ExpenseResponse.fromEntity(expenseRepository.save(expense));
    }

    public ExpenseResponse update(long id, @Valid ExpenseRequest request) {
        long companyId = tenantContext.currentCompanyId();
        Expense expense = findEntity(id, companyId);
        apply(expense, request, companyId);
        return ExpenseResponse.fromEntity(expenseRepository.save(expense));
    }

    public void delete(long id) {
        expenseRepository.delete(findEntity(id, tenantContext.currentCompanyId()));
    }

    public ExpenseSummaryResponse summary(Long vehicleId) {
        long companyId = tenantContext.currentCompanyId();
        BigDecimal fuelTotal;
        BigDecimal maintTotal;
        if (vehicleId == null) {
            fuelTotal = sumFuelCosts(fuelLogRepository.findByCompanyId(companyId));
            maintTotal = sumMaintenanceCosts(maintenanceLogRepository.findByCompanyId(companyId));
        } else {
            if (!vehicleRepository.existsByIdAndCompanyId(vehicleId, companyId)) {
                throw new ResourceNotFoundException("Vehicle", vehicleId);
            }
            fuelTotal = sumFuelCosts(fuelLogRepository.findByCompanyIdAndVehicleId(companyId, vehicleId));
            maintTotal = sumMaintenanceCosts(
                    maintenanceLogRepository.findByCompanyIdAndVehicleId(companyId, vehicleId));
        }
        return new ExpenseSummaryResponse(fuelTotal.add(maintTotal));
    }

    private BigDecimal sumFuelCosts(List<FuelLog> logs) {
        return logs.stream()
                .map(FuelLog::getCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumMaintenanceCosts(List<MaintenanceLog> logs) {
        return logs.stream()
                .map(MaintenanceLog::getCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void apply(Expense expense, ExpenseRequest request, long companyId) {
        Vehicle vehicle = request.vehicleId() == null ? null : getVehicle(request.vehicleId(), companyId);
        Trip trip = request.tripId() == null ? null : getTrip(request.tripId(), companyId);
        MaintenanceLog maintenanceLog = request.maintenanceLogId() == null
                ? null
                : getMaintenance(request.maintenanceLogId(), companyId);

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

    private Vehicle getVehicle(long id, long companyId) {
        return vehicleRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    private Trip getTrip(long id, long companyId) {
        return tripRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip", id));
    }

    private MaintenanceLog getMaintenance(long id, long companyId) {
        return maintenanceLogRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance", id));
    }

    private Expense findEntity(long id, long companyId) {
        return expenseRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private Sort buildSort(String sortBy, String sortOrder) {
        String property = (sortBy != null && SORTABLE.contains(sortBy)) ? sortBy : "date";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortOrder) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
