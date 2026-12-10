package in.th.transitops.service;

import in.th.transitops.dto.AnalyticsKpisResponse;
import in.th.transitops.dto.CostliestVehicle;
import in.th.transitops.dto.MonthlyRevenuePoint;
import in.th.transitops.dto.VehicleCostResponse;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.FuelLogRepository;
import in.th.transitops.repos.MaintenanceLogRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.repos.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final VehicleRepository vehicleRepository;
    private final TripRepository tripRepository;
    private final FuelLogRepository fuelLogRepository;
    private final MaintenanceLogRepository maintenanceLogRepository;

    public AnalyticsKpisResponse kpis() {
        List<Trip> completedTrips = completedTrips();

        BigDecimal distance = sum(completedTrips, Trip::getPlannedDistance);
        BigDecimal tripFuel = sum(completedTrips, Trip::getFuelConsumed);
        BigDecimal fuel = tripFuel.signum() > 0
                ? tripFuel
                : nullToZero(fuelLogRepository.sumLiters());
        BigDecimal fuelEfficiency = fuel.signum() > 0
                ? distance.divide(fuel, 2, RoundingMode.HALF_UP)
                : ZERO;

        long totalVehicles = vehicleRepository.count();
        long activeVehicles = vehicleRepository.countByStatus(VehicleStatus.ON_TRIP);
        BigDecimal utilization = totalVehicles == 0
                ? ZERO
                : BigDecimal.valueOf(activeVehicles)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(totalVehicles), 2, RoundingMode.HALF_UP);

        BigDecimal fuelCost = nullToZero(fuelLogRepository.sumCost());
        BigDecimal maintenanceCost = nullToZero(maintenanceLogRepository.sumCost());
        BigDecimal operationalCost = fuelCost.add(maintenanceCost);

        BigDecimal revenue = sum(completedTrips, Trip::getRevenue);
        BigDecimal acquisitionCost = vehicleRepository.findAll().stream()
                .map(Vehicle::getAcquisitionCost)
                .map(AnalyticsService::nullToZero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal roi = acquisitionCost.signum() > 0
                ? revenue.subtract(operationalCost)
                        .multiply(HUNDRED)
                        .divide(acquisitionCost, 2, RoundingMode.HALF_UP)
                : ZERO;

        return new AnalyticsKpisResponse(fuelEfficiency, utilization, operationalCost, roi);
    }

    public List<MonthlyRevenuePoint> monthlyRevenue() {
        Map<YearMonth, BigDecimal> revenueByMonth = new TreeMap<>();
        for (Trip trip : completedTrips()) {
            Instant completedAt = trip.getCompletedAt() != null
                    ? trip.getCompletedAt()
                    : trip.getDispatchedAt();
            if (completedAt == null) {
                continue;
            }
            YearMonth month = YearMonth.from(completedAt.atZone(ZoneId.systemDefault()));
            revenueByMonth.merge(month, nullToZero(trip.getRevenue()), BigDecimal::add);
        }
        return revenueByMonth.entrySet().stream()
                .map(entry -> new MonthlyRevenuePoint(entry.getKey().toString(), entry.getValue()))
                .toList();
    }

    public List<CostliestVehicle> topCostliestVehicles(int limit) {
        int cappedLimit = Math.min(Math.max(limit, 1), 50);
        return vehicleRepository.findAll().stream()
                .map(vehicle -> new CostliestVehicle(
                        vehicle.getRegId(),
                        toCostResponse(vehicle).totalOperationalCost()))
                .filter(item -> item.cost().signum() > 0)
                .sorted((left, right) -> {
                    int byCost = right.cost().compareTo(left.cost());
                    return byCost != 0 ? byCost : left.vehicleName().compareTo(right.vehicleName());
                })
                .limit(cappedLimit)
                .toList();
    }

    public List<VehicleCostResponse> vehicleCosts() {
        return vehicleRepository.findAll().stream()
                .map(this::toCostResponse)
                .sorted(Comparator.comparing(
                        VehicleCostResponse::regId,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    public VehicleCostResponse vehicleCost(long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
        return toCostResponse(vehicle);
    }

    private VehicleCostResponse toCostResponse(Vehicle vehicle) {
        BigDecimal fuelCost = nullToZero(fuelLogRepository.sumCostByVehicle(vehicle.getId()));
        BigDecimal maintenanceCost = nullToZero(maintenanceLogRepository.sumCostByVehicle(vehicle.getId()));
        return new VehicleCostResponse(
                vehicle.getId(),
                vehicle.getRegId(),
                vehicle.getModel(),
                fuelCost,
                maintenanceCost,
                fuelCost.add(maintenanceCost)
        );
    }

    private List<Trip> completedTrips() {
        return tripRepository.findByLifecycle(TripLifecycle.COMPLETED);
    }

    private static BigDecimal sum(List<Trip> trips, Function<Trip, BigDecimal> mapper) {
        return trips.stream()
                .map(mapper)
                .map(AnalyticsService::nullToZero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? ZERO : value;
    }
}
