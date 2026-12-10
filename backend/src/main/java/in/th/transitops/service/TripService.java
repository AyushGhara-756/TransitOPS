package in.th.transitops.service;

import in.th.transitops.dto.CompleteTripRequest;
import in.th.transitops.dto.TripCsvRow;
import in.th.transitops.dto.TripRequest;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.BadRequestException;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.exception.ResourceNotFoundException;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.utils.CsvParser;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Validated
@RequiredArgsConstructor
public class TripService {

    private static final String RESOURCE = "Trip";
    private static final double AVERAGE_SPEED_KM_PER_HOUR = 50.0;

    private final TripRepository tripRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;

    public List<TripResponse> getAll() {
        return tripRepository.findAll().stream()
                .map(TripResponse::fromEntity)
                .toList();
    }

    public List<TripResponse> getLive() {
        return tripRepository.findByLifecycleInOrderByIdDesc(
                        List.of(TripLifecycle.DISPATCHED, TripLifecycle.DRAFT)).stream()
                .map(this::toResponseWithEta)
                .toList();
    }

    public List<TripResponse> recent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return tripRepository.findRecent(PageRequest.of(0, safeLimit)).stream()
                .map(this::toResponseWithEta)
                .toList();
    }

    public PagedModel<TripResponse> findAll(String search, String status, Pageable pageable) {
        Specification<Trip> spec = Specification
                .where(ResourceSpecs.<Trip>search(search, "source", "destination"))
                .and(ResourceSpecs.<Trip, TripLifecycle>equals("lifecycle", parseStatus(status)));
        return new PagedModel<>(tripRepository.findAll(spec, pageable)
                .map(TripResponse::fromEntity));
    }

    public TripResponse getById(long id) {
        return toResponseWithEta(findEntity(id));
    }

    public List<Trip> findByActiveAndPending() {
        List<Trip> trips = new ArrayList<>(
                tripRepository.findByLifecycleOrderByIdDesc(TripLifecycle.DISPATCHED, PageRequest.of(0, 1000)));
        trips.addAll(tripRepository.findByLifecycle(TripLifecycle.DRAFT));
        return trips;
    }

    @Transactional
    public TripResponse create(@Valid TripRequest request) {
        validateCargo(request.weight());
        Vehicle vehicle = getVehicle(request.vehicleId());
        Driver driver = getDriver(request.driverId());
        assertVehicleSelectable(vehicle);
        assertDriverAssignable(driver);
        assertCargoFits(request.weight(), vehicle);

        Trip trip = new Trip();
        applyRequest(trip, request, vehicle, driver);
        trip.setLifecycle(TripLifecycle.DRAFT);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    @Transactional
    public List<Trip> createFromCsv(MultipartFile file) {
        List<TripCsvRow> rows = new CsvParser().extractCsv(file, TripCsvRow.class);
        List<Trip> trips = new ArrayList<>();
        int rowNumber = 1;
        for (TripCsvRow row : rows) {
            rowNumber++;
            if (isBlank(row.getSource()) || isBlank(row.getDestination())) {
                throw new BadRequestException("CSV row " + rowNumber + ": source and destination are required");
            }
            Vehicle vehicle = resolveCsvVehicle(row, rowNumber);
            Driver driver = resolveCsvDriver(row, rowNumber);
            BigDecimal weight = row.getWeight() != null ? row.getWeight() : row.getCargoWeight();
            BigDecimal distance = row.getPlannedDistance() != null ? row.getPlannedDistance() : row.getDistance();
            validateCargo(weight);
            assertVehicleSelectable(vehicle);
            assertDriverAssignable(driver);
            assertCargoFits(weight, vehicle);

            Trip trip = new Trip();
            trip.setSource(row.getSource().trim());
            trip.setDestination(row.getDestination().trim());
            trip.setVehicle(vehicle);
            trip.setDriver(driver);
            trip.setWeight(weight);
            trip.setPlannedDistance(distance == null ? BigDecimal.ZERO : distance);
            trip.setLifecycle(TripLifecycle.DRAFT);
            trips.add(trip);
        }
        return tripRepository.saveAll(trips);
    }

    private Vehicle resolveCsvVehicle(TripCsvRow row, int rowNumber) {
        String regId = firstNonBlank(row.getVehicleRegId(), row.getRegId());
        if (!isBlank(regId)) {
            return vehicleRepository.findByRegId(regId.trim())
                    .orElseThrow(() -> new BadRequestException(
                            "CSV row " + rowNumber + ": unknown vehicle registration " + regId));
        }
        Long id = row.getVehicleId() != null ? row.getVehicleId() : row.getVehicleIdSnake();
        if (id == null) {
            throw new BadRequestException("CSV row " + rowNumber + ": vehicleRegId or vehicleId is required");
        }
        return getVehicle(id);
    }

    private Driver resolveCsvDriver(TripCsvRow row, int rowNumber) {
        String license = firstNonBlank(row.getDriverLicenseNo(), row.getLicenseNo());
        if (!isBlank(license)) {
            return driverRepository.findByLicenseNo(license.trim())
                    .orElseThrow(() -> new BadRequestException(
                            "CSV row " + rowNumber + ": unknown driver license " + license));
        }
        Long id = row.getDriverId() != null ? row.getDriverId() : row.getDriverIdSnake();
        if (id == null) {
            throw new BadRequestException("CSV row " + rowNumber + ": driverLicenseNo or driverId is required");
        }
        return getDriver(id);
    }

    private String firstNonBlank(String first, String second) {
        return !isBlank(first) ? first : second;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Transactional
    public TripResponse update(long id, @Valid TripRequest request) {
        Trip trip = findEntity(id);
        if (trip.getLifecycle() != TripLifecycle.DRAFT) {
            throw new ConflictException("Only draft trips can be updated");
        }
        validateCargo(request.weight());
        Vehicle vehicle = getVehicle(request.vehicleId());
        Driver driver = getDriver(request.driverId());
        assertVehicleSelectable(vehicle);
        assertDriverAssignable(driver);
        assertCargoFits(request.weight(), vehicle);
        applyRequest(trip, request, vehicle, driver);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    @Transactional
    public TripResponse dispatch(long id) {
        Trip trip = findEntityForUpdate(id);
        if (trip.getLifecycle() != TripLifecycle.DRAFT) {
            throw new ConflictException("Only draft trips can be dispatched");
        }

        Vehicle vehicle = vehicleRepository.findByIdForUpdate(trip.getVehicle().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", trip.getVehicle().getId()));
        Driver driver = driverRepository.findByIdForUpdate(trip.getDriver().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver", trip.getDriver().getId()));
        assertVehicleAssignable(vehicle);
        assertDriverAssignable(driver);
        assertCargoFits(trip.getWeight(), vehicle);

        vehicle.setStatus(VehicleStatus.ON_TRIP);
        driver.setStatus(DriverStatus.ON_TRIP);
        trip.setLifecycle(TripLifecycle.DISPATCHED);
        trip.setDispatchedAt(Instant.now());

        vehicleRepository.save(vehicle);
        driverRepository.save(driver);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    @Transactional
    public TripResponse complete(long id, CompleteTripRequest request) {
        Trip trip = findEntityForUpdate(id);
        if (trip.getLifecycle() != TripLifecycle.DISPATCHED) {
            throw new ConflictException("Only dispatched trips can be completed");
        }

        Vehicle vehicle = vehicleRepository.findByIdForUpdate(trip.getVehicle().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", trip.getVehicle().getId()));
        Driver driver = driverRepository.findByIdForUpdate(trip.getDriver().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver", trip.getDriver().getId()));

        if (request != null) {
            if (request.finalOdometer() != null) {
                BigDecimal currentOdometer = vehicle.getOdometer() == null ? BigDecimal.ZERO : vehicle.getOdometer();
                if (request.finalOdometer().compareTo(currentOdometer) < 0) {
                    throw new BadRequestException("Final odometer cannot be less than the current odometer");
                }
                trip.setFinalOdometer(request.finalOdometer());
                vehicle.setOdometer(request.finalOdometer());
            } else if (trip.getPlannedDistance() != null) {
                BigDecimal current = vehicle.getOdometer() == null ? BigDecimal.ZERO : vehicle.getOdometer();
                vehicle.setOdometer(current.add(trip.getPlannedDistance()));
            }
            trip.setFuelConsumed(request.fuelConsumed());
            trip.setRevenue(request.revenue());
        }

        vehicle.setStatus(VehicleStatus.AVAILABLE);
        driver.setStatus(DriverStatus.AVAILABLE);
        trip.setLifecycle(TripLifecycle.COMPLETED);
        trip.setCompletedAt(Instant.now());

        vehicleRepository.save(vehicle);
        driverRepository.save(driver);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    @Transactional
    public TripResponse cancel(long id) {
        Trip trip = findEntityForUpdate(id);
        if (trip.getLifecycle() != TripLifecycle.DRAFT && trip.getLifecycle() != TripLifecycle.DISPATCHED) {
            throw new ConflictException("Only draft or dispatched trips can be cancelled");
        }

        if (trip.getLifecycle() == TripLifecycle.DISPATCHED) {
            vehicleRepository.findByIdForUpdate(trip.getVehicle().getId()).ifPresent(vehicle -> {
                vehicle.setStatus(VehicleStatus.AVAILABLE);
                vehicleRepository.save(vehicle);
            });
            driverRepository.findByIdForUpdate(trip.getDriver().getId()).ifPresent(driver -> {
                driver.setStatus(DriverStatus.AVAILABLE);
                driverRepository.save(driver);
            });
        }
        trip.setLifecycle(TripLifecycle.CANCELLED);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    @Transactional
    public void delete(long id) {
        Trip trip = findEntity(id);
        if (trip.getLifecycle() != TripLifecycle.DRAFT) {
            throw new ConflictException("Only draft trips can be deleted");
        }
        tripRepository.delete(trip);
    }

    private void applyRequest(Trip trip, TripRequest request, Vehicle vehicle, Driver driver) {
        trip.setSource(request.source());
        trip.setDestination(request.destination());
        trip.setVehicle(vehicle);
        trip.setDriver(driver);
        trip.setWeight(request.weight());
        trip.setPlannedDistance(request.plannedDistance() == null ? BigDecimal.ZERO : request.plannedDistance());
    }

    private void validateCargo(BigDecimal weight) {
        if (weight == null) {
            throw new BadRequestException("Cargo weight is required");
        }
    }

    private void assertCargoFits(BigDecimal weight, Vehicle vehicle) {
        if (weight == null) {
            throw new BadRequestException("Cargo weight is required");
        }
        BigDecimal capacity = vehicle.getMaxLoad() == null ? BigDecimal.ZERO : vehicle.getMaxLoad();
        if (weight.compareTo(capacity) > 0) {
            throw new ConflictException("Cargo weight " + weight + " exceeds vehicle capacity " + capacity);
        }
    }

    private void assertVehicleSelectable(Vehicle vehicle) {
        if (vehicle.getStatus() != VehicleStatus.AVAILABLE) {
            throw new ConflictException("Vehicle is not available for assignment");
        }
    }

    private void assertVehicleAssignable(Vehicle vehicle) {
        if (vehicle.getStatus() != VehicleStatus.AVAILABLE) {
            throw new ConflictException("Vehicle " + vehicle.getRegId() + " is not available for dispatch");
        }
    }

    private void assertDriverAssignable(Driver driver) {
        if (driver.getStatus() != DriverStatus.AVAILABLE) {
            throw new ConflictException("Driver " + driver.getName() + " is not available for assignment");
        }
        if (driver.getExpiry() == null || driver.getExpiry().isBefore(LocalDate.now())) {
            throw new ConflictException("Driver " + driver.getName() + " has an expired license");
        }
    }

    private Vehicle getVehicle(long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    private Driver getDriver(long id) {
        return driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver", id));
    }

    private Trip findEntity(long id) {
        return tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    private Trip findEntityForUpdate(long id) {
        return tripRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    public TripLifecycle parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String key = status.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        try {
            return TripLifecycle.valueOf(key);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown trip status: " + status);
        }
    }

    private TripResponse toResponseWithEta(Trip trip) {
        return TripResponse.fromEntity(trip, computeEta(trip));
    }

    private String computeEta(Trip trip) {
        if (trip.getLifecycle() != TripLifecycle.DISPATCHED || trip.getDispatchedAt() == null) {
            return null;
        }
        BigDecimal distance = trip.getPlannedDistance();
        if (distance == null || distance.signum() <= 0) {
            return null;
        }
        long minutes = distance
                .divide(BigDecimal.valueOf(AVERAGE_SPEED_KM_PER_HOUR), 2, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(60))
                .longValue();
        return trip.getDispatchedAt().plus(Duration.ofMinutes(minutes)).toString();
    }
}
