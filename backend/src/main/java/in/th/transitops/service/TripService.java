package in.th.transitops.service;

import in.th.transitops.dto.CompleteTripRequest;
import in.th.transitops.dto.TripCsvRow;
import in.th.transitops.dto.TripRequest;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.entity.Company;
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
import in.th.transitops.security.TenantContext;
import in.th.transitops.utils.CsvParser;
import in.th.transitops.utils.ResourceSpecs;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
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

@Slf4j
@Service
@Validated
public class TripService {

    private static final String RESOURCE = "Trip";
    private static final double AVERAGE_SPEED_KM_PER_HOUR = 50.0;

    private final TripRepository tripRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final TenantContext tenantContext;
    private final MongoTemplate mongoTemplate;
    private final TrackingService trackingService;

    public TripService(
            TripRepository tripRepository,
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            TenantContext tenantContext,
            MongoTemplate mongoTemplate
    ) {
        this(tripRepository, vehicleRepository, driverRepository, tenantContext, mongoTemplate, null);
    }

    @Autowired
    public TripService(
            TripRepository tripRepository,
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            TenantContext tenantContext,
            MongoTemplate mongoTemplate,
            TrackingService trackingService
    ) {
        this.tripRepository = tripRepository;
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.tenantContext = tenantContext;
        this.mongoTemplate = mongoTemplate;
        this.trackingService = trackingService;
    }

    public List<TripResponse> getAll() {
        return tripRepository.findByCompanyId(tenantContext.currentCompanyId()).stream()
                .map(TripResponse::fromEntity)
                .toList();
    }

    public List<TripResponse> getLive() {
        return tripRepository.findByCompanyIdAndLifecycleInOrderByIdDesc(
                        tenantContext.currentCompanyId(),
                        List.of(TripLifecycle.DISPATCHED, TripLifecycle.DRAFT)).stream()
                .map(this::toResponseWithEta)
                .toList();
    }

    public List<TripResponse> recent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return tripRepository.findByCompanyIdOrderByIdDesc(
                        tenantContext.currentCompanyId(),
                        PageRequest.of(0, safeLimit)).stream()
                .map(this::toResponseWithEta)
                .toList();
    }

    public PagedModel<TripResponse> findAll(String search, String status, Pageable pageable) {
        Query query = ResourceSpecs.buildQuery(
                ResourceSpecs.hasCompany(tenantContext.currentCompanyId()),
                ResourceSpecs.search(search, "source", "destination"),
                ResourceSpecs.equalsIfPresent("lifecycle", parseStatus(status))
        );
        return new PagedModel<>(ResourceSpecs.findPage(mongoTemplate, query, pageable, Trip.class)
                .map(TripResponse::fromEntity));
    }

    public TripResponse getById(long id) {
        return toResponseWithEta(findEntity(id, tenantContext.currentCompanyId()));
    }

    public List<Trip> findByActiveAndPending() {
        long companyId = tenantContext.currentCompanyId();
        List<Trip> trips = new ArrayList<>(
                tripRepository.findByCompanyIdAndLifecycleOrderByIdDesc(
                        companyId, TripLifecycle.DISPATCHED, PageRequest.of(0, 1000)));
        trips.addAll(tripRepository.findByCompanyIdAndLifecycle(companyId, TripLifecycle.DRAFT));
        return trips;
    }

    public TripResponse create(@Valid TripRequest request) {
        Company company = tenantContext.currentCompany();
        validateCargo(request.weight());
        Vehicle vehicle = getVehicle(request.vehicleId(), company.getId());
        Driver driver = getDriver(request.driverId(), company.getId());
        assertVehicleSelectable(vehicle);
        assertDriverAssignable(driver);
        assertCargoFits(request.weight(), vehicle);

        Trip trip = new Trip();
        trip.setCompany(company);
        applyRequest(trip, request, vehicle, driver);
        trip.setLifecycle(TripLifecycle.DRAFT);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    public List<Trip> createFromCsv(MultipartFile file) {
        Company company = tenantContext.currentCompany();
        List<TripCsvRow> rows = new CsvParser().extractCsv(file, TripCsvRow.class);
        List<Trip> trips = new ArrayList<>();
        int rowNumber = 1;
        for (TripCsvRow row : rows) {
            rowNumber++;
            if (isBlank(row.getSource()) || isBlank(row.getDestination())) {
                throw new BadRequestException("CSV row " + rowNumber + ": source and destination are required");
            }
            Vehicle vehicle = resolveCsvVehicle(row, rowNumber, company.getId());
            Driver driver = resolveCsvDriver(row, rowNumber, company.getId());
            BigDecimal weight = row.getWeight() != null ? row.getWeight() : row.getCargoWeight();
            BigDecimal distance = row.getPlannedDistance() != null ? row.getPlannedDistance() : row.getDistance();
            validateCargo(weight);
            assertVehicleSelectable(vehicle);
            assertDriverAssignable(driver);
            assertCargoFits(weight, vehicle);

            Trip trip = new Trip();
            trip.setCompany(company);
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

    private Vehicle resolveCsvVehicle(TripCsvRow row, int rowNumber, long companyId) {
        String regId = firstNonBlank(row.getVehicleRegId(), row.getRegId());
        if (!isBlank(regId)) {
            return vehicleRepository.findByRegIdAndCompanyId(regId.trim(), companyId)
                    .orElseThrow(() -> new BadRequestException(
                            "CSV row " + rowNumber + ": unknown vehicle registration " + regId));
        }
        Long id = row.getVehicleId() != null ? row.getVehicleId() : row.getVehicleIdSnake();
        if (id == null) {
            throw new BadRequestException("CSV row " + rowNumber + ": vehicleRegId or vehicleId is required");
        }
        return getVehicle(id, companyId);
    }

    private Driver resolveCsvDriver(TripCsvRow row, int rowNumber, long companyId) {
        String license = firstNonBlank(row.getDriverLicenseNo(), row.getLicenseNo());
        if (!isBlank(license)) {
            return driverRepository.findByLicenseNoAndCompanyId(license.trim(), companyId)
                    .orElseThrow(() -> new BadRequestException(
                            "CSV row " + rowNumber + ": unknown driver license " + license));
        }
        Long id = row.getDriverId() != null ? row.getDriverId() : row.getDriverIdSnake();
        if (id == null) {
            throw new BadRequestException("CSV row " + rowNumber + ": driverLicenseNo or driverId is required");
        }
        return getDriver(id, companyId);
    }

    private String firstNonBlank(String first, String second) {
        return !isBlank(first) ? first : second;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public TripResponse update(long id, @Valid TripRequest request) {
        long companyId = tenantContext.currentCompanyId();
        Trip trip = findEntity(id, companyId);
        if (trip.getLifecycle() != TripLifecycle.DRAFT) {
            throw new ConflictException("Only draft trips can be updated");
        }
        validateCargo(request.weight());
        Vehicle vehicle = getVehicle(request.vehicleId(), companyId);
        Driver driver = getDriver(request.driverId(), companyId);
        assertVehicleSelectable(vehicle);
        assertDriverAssignable(driver);
        assertCargoFits(request.weight(), vehicle);
        applyRequest(trip, request, vehicle, driver);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    public TripResponse dispatch(long id) {
        long companyId = tenantContext.currentCompanyId();
        Trip trip = findEntity(id, companyId);
        if (trip.getLifecycle() != TripLifecycle.DRAFT) {
            throw new ConflictException("Only draft trips can be dispatched");
        }

        Vehicle vehicle = getVehicle(trip.getVehicle().getId(), companyId);
        Driver driver = getDriver(trip.getDriver().getId(), companyId);
        assertVehicleAssignable(vehicle);
        assertDriverAssignable(driver);
        assertCargoFits(trip.getWeight(), vehicle);

        vehicle.setStatus(VehicleStatus.ON_TRIP);
        driver.setStatus(DriverStatus.ON_TRIP);
        trip.setLifecycle(TripLifecycle.DISPATCHED);
        trip.setDispatchedAt(Instant.now());

        vehicleRepository.save(vehicle);
        driverRepository.save(driver);
        Trip saved = tripRepository.save(trip);
        if (trackingService != null) {
            trackingService.initializeOnTripDispatch(saved, vehicle);
        }
        return toResponseWithEta(saved);
    }

    public TripResponse complete(long id, CompleteTripRequest request) {
        long companyId = tenantContext.currentCompanyId();
        Trip trip = findEntity(id, companyId);
        if (trip.getLifecycle() != TripLifecycle.DISPATCHED) {
            throw new ConflictException("Only dispatched trips can be completed");
        }

        Vehicle vehicle = getVehicle(trip.getVehicle().getId(), companyId);
        Driver driver = getDriver(trip.getDriver().getId(), companyId);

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
        Trip saved = tripRepository.save(trip);
        if (trackingService != null) {
            trackingService.finalizeOnTripEnd(saved, vehicle, true);
        }
        return TripResponse.fromEntity(saved);
    }

    public TripResponse cancel(long id) {
        long companyId = tenantContext.currentCompanyId();
        Trip trip = findEntity(id, companyId);
        if (trip.getLifecycle() != TripLifecycle.DRAFT && trip.getLifecycle() != TripLifecycle.DISPATCHED) {
            throw new ConflictException("Only draft or dispatched trips can be cancelled");
        }

        if (trip.getLifecycle() == TripLifecycle.DISPATCHED) {
            vehicleRepository.findByIdAndCompanyId(trip.getVehicle().getId(), companyId)
                    .ifPresent(vehicle -> {
                        vehicle.setStatus(VehicleStatus.AVAILABLE);
                        vehicleRepository.save(vehicle);
                        if (trackingService != null) {
                            trackingService.finalizeOnTripEnd(trip, vehicle, false);
                        }
                    });
            driverRepository.findByIdAndCompanyId(trip.getDriver().getId(), companyId)
                    .ifPresent(driver -> {
                        driver.setStatus(DriverStatus.AVAILABLE);
                        driverRepository.save(driver);
                    });
        }
        trip.setLifecycle(TripLifecycle.CANCELLED);
        return TripResponse.fromEntity(tripRepository.save(trip));
    }

    public void delete(long id) {
        Trip trip = findEntity(id, tenantContext.currentCompanyId());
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
        trip.setOriginLat(request.originLat());
        trip.setOriginLon(request.originLon());
        trip.setDestinationLat(request.destinationLat());
        trip.setDestinationLon(request.destinationLon());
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

    private Vehicle getVehicle(long id, long companyId) {
        return vehicleRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", id));
    }

    private Driver getDriver(long id, long companyId) {
        return driverRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver", id));
    }

    private Trip findEntity(long id, long companyId) {
        return tripRepository.findByIdAndCompanyId(id, companyId)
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
        if (trackingService != null && trip.getVehicle() != null) {
            var liveEta = trackingService.getCachedEtaIfPresent(trip.getVehicle().getId(), trip.getCompanyId());
            if (liveEta.isPresent()) {
                return liveEta.get().toString();
            }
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
