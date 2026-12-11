package in.th.transitops.service;

import in.th.transitops.dto.CompleteTripRequest;
import in.th.transitops.dto.TripRequest;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.entity.Company;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Trip;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.TripRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.security.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    private static final long COMPANY_ID = 1L;

    @Mock
    private TripRepository tripRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private DriverRepository driverRepository;
    @Mock
    private TenantContext tenantContext;
    @Mock
    private MongoTemplate mongoTemplate;

    private TripService service;
    private Company company;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setId(COMPANY_ID);
        company.setName("Test Co");
        company.setCompanyCode("COMP-TEST");
        lenient().when(tenantContext.currentCompanyId()).thenReturn(COMPANY_ID);
        lenient().when(tenantContext.currentCompany()).thenReturn(company);
        service = new TripService(tripRepository, vehicleRepository, driverRepository, tenantContext, mongoTemplate);
    }

    @Test
    void dispatchRejectsRetiredVehicle() {
        Trip trip = draftTrip();
        Vehicle vehicle = vehicle(VehicleStatus.RETIRED);
        stubDispatchLookups(trip, vehicle, driver(DriverStatus.AVAILABLE, LocalDate.now().plusYears(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
        verify(tripRepository, never()).save(any(Trip.class));
    }

    @Test
    void dispatchRejectsInShopVehicle() {
        Trip trip = draftTrip();
        Vehicle vehicle = vehicle(VehicleStatus.IN_SHOP);
        stubDispatchLookups(trip, vehicle, driver(DriverStatus.AVAILABLE, LocalDate.now().plusYears(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
    }

    @Test
    void dispatchRejectsVehicleOnTrip() {
        Trip trip = draftTrip();
        Vehicle vehicle = vehicle(VehicleStatus.ON_TRIP);
        stubDispatchLookups(trip, vehicle, driver(DriverStatus.AVAILABLE, LocalDate.now().plusYears(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
    }

    @Test
    void dispatchRejectsSuspendedDriver() {
        Trip trip = draftTrip();
        stubDispatchLookups(trip, vehicle(VehicleStatus.AVAILABLE), driver(DriverStatus.SUSPENDED, LocalDate.now().plusYears(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
    }

    @Test
    void dispatchRejectsDriverOnTrip() {
        Trip trip = draftTrip();
        stubDispatchLookups(trip, vehicle(VehicleStatus.AVAILABLE), driver(DriverStatus.ON_TRIP, LocalDate.now().plusYears(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
    }

    @Test
    void dispatchRejectsExpiredLicense() {
        Trip trip = draftTrip();
        stubDispatchLookups(trip, vehicle(VehicleStatus.AVAILABLE), driver(DriverStatus.AVAILABLE, LocalDate.now().minusDays(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
    }

    @Test
    void dispatchRejectsCargoExceedingCapacity() {
        Trip trip = draftTrip();
        trip.setWeight(new BigDecimal("1001"));
        stubDispatchLookups(trip, vehicle(VehicleStatus.AVAILABLE), driver(DriverStatus.AVAILABLE, LocalDate.now().plusYears(1)));

        assertThrows(ConflictException.class, () -> service.dispatch(1L));
    }

    @Test
    void dispatchSetsBothResourcesOnTrip() {
        Trip trip = draftTrip();
        Vehicle vehicle = vehicle(VehicleStatus.AVAILABLE);
        Driver driver = driver(DriverStatus.AVAILABLE, LocalDate.now().plusYears(1));
        stubDispatchLookups(trip, vehicle, driver);
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TripResponse response = service.dispatch(1L);

        assertThat(response.lifecycle()).isEqualTo(TripLifecycle.DISPATCHED);
        assertThat(vehicle.getStatus()).isEqualTo(VehicleStatus.ON_TRIP);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.ON_TRIP);
        assertThat(trip.getDispatchedAt()).isNotNull();
    }

    @Test
    void completingTripRestoresAvailabilityAndUpdatesOdometer() {
        Trip trip = dispatchedTrip();
        Vehicle vehicle = vehicle(VehicleStatus.ON_TRIP);
        vehicle.setOdometer(new BigDecimal("1000.00"));
        Driver driver = driver(DriverStatus.ON_TRIP, LocalDate.now().plusYears(1));
        stubDispatchLookups(trip, vehicle, driver);
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TripResponse response = service.complete(1L,
                new CompleteTripRequest(null, new BigDecimal("25"), new BigDecimal("5000")));

        assertThat(response.lifecycle()).isEqualTo(TripLifecycle.COMPLETED);
        assertThat(vehicle.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.AVAILABLE);
        assertThat(vehicle.getOdometer()).isEqualByComparingTo("1100.00");
        assertThat(trip.getCompletedAt()).isNotNull();
    }

    @Test
    void cancellingDispatchedTripRestoresAvailability() {
        Trip trip = dispatchedTrip();
        Vehicle vehicle = vehicle(VehicleStatus.ON_TRIP);
        Driver driver = driver(DriverStatus.ON_TRIP, LocalDate.now().plusYears(1));
        stubDispatchLookups(trip, vehicle, driver);
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TripResponse response = service.cancel(1L);

        assertThat(response.lifecycle()).isEqualTo(TripLifecycle.CANCELLED);
        assertThat(vehicle.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.AVAILABLE);
    }

    @Test
    void updatingNonDraftTripIsRejected() {
        Trip trip = dispatchedTrip();
        when(tripRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(trip));

        assertThrows(ConflictException.class, () -> service.update(1L, tripRequest()));
    }

    @Test
    void deletingNonDraftTripIsRejected() {
        Trip trip = dispatchedTrip();
        when(tripRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(trip));

        assertThrows(ConflictException.class, () -> service.delete(1L));
        verify(tripRepository, never()).delete(any(Trip.class));
    }

    @Test
    void creatingTripRejectsUnavailableVehicle() {
        when(vehicleRepository.findByIdAndCompanyId(1L, COMPANY_ID))
                .thenReturn(Optional.of(vehicle(VehicleStatus.IN_SHOP)));
        when(driverRepository.findByIdAndCompanyId(2L, COMPANY_ID))
                .thenReturn(Optional.of(driver(DriverStatus.AVAILABLE, LocalDate.now().plusYears(1))));

        assertThrows(ConflictException.class, () -> service.create(tripRequest()));
    }

    @Test
    void getLiveIncludesDispatchedAndDraftTripsWithEtaForDispatched() {
        Vehicle v = vehicle(VehicleStatus.ON_TRIP);
        Driver d = driver(DriverStatus.ON_TRIP, LocalDate.now().plusYears(1));
        Trip dispatched = dispatchedTrip();
        dispatched.setVehicle(v);
        dispatched.setDriver(d);
        Trip draft = draftTrip();
        draft.setId(2L);
        draft.setVehicle(v);
        draft.setDriver(d);

        when(tripRepository.findByCompanyIdAndLifecycleInOrderByIdDesc(
                COMPANY_ID,
                java.util.List.of(TripLifecycle.DISPATCHED, TripLifecycle.DRAFT)))
                .thenReturn(java.util.List.of(draft, dispatched));

        java.util.List<TripResponse> live = service.getLive();
        assertThat(live).hasSize(2);
        assertThat(live.get(0).lifecycle()).isEqualTo(TripLifecycle.DRAFT);
        assertThat(live.get(0).eta()).isNull();
        assertThat(live.get(1).lifecycle()).isEqualTo(TripLifecycle.DISPATCHED);
        assertThat(live.get(1).eta()).isNotBlank();
    }

    private void stubDispatchLookups(Trip trip, Vehicle vehicle, Driver driver) {
        trip.setVehicle(vehicle);
        trip.setDriver(driver);
        when(tripRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(trip));
        when(vehicleRepository.findByIdAndCompanyId(vehicle.getId(), COMPANY_ID))
                .thenReturn(Optional.of(vehicle));
        when(driverRepository.findByIdAndCompanyId(driver.getId(), COMPANY_ID))
                .thenReturn(Optional.of(driver));
    }

    private Trip draftTrip() {
        Trip trip = new Trip();
        trip.setId(1L);
        trip.setSource("Depot A");
        trip.setDestination("Depot B");
        trip.setWeight(new BigDecimal("500"));
        trip.setPlannedDistance(new BigDecimal("100"));
        trip.setLifecycle(TripLifecycle.DRAFT);
        return trip;
    }

    private Trip dispatchedTrip() {
        Trip trip = draftTrip();
        trip.setLifecycle(TripLifecycle.DISPATCHED);
        trip.setDispatchedAt(java.time.Instant.now());
        return trip;
    }

    private Vehicle vehicle(VehicleStatus status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setRegId("KA-01-AB-1234");
        vehicle.setModel("Tata Ace");
        vehicle.setMaxLoad(new BigDecimal("1000"));
        vehicle.setOdometer(BigDecimal.ZERO);
        vehicle.setStatus(status);
        return vehicle;
    }

    private Driver driver(DriverStatus status, LocalDate expiry) {
        Driver driver = new Driver();
        driver.setId(2L);
        driver.setName("Ravi Kumar");
        driver.setStatus(status);
        driver.setExpiry(expiry);
        return driver;
    }

    private TripRequest tripRequest() {
        return new TripRequest(
                "Depot A",
                "Depot B",
                1L,
                2L,
                new BigDecimal("500"),
                new BigDecimal("100")
        );
    }
}
