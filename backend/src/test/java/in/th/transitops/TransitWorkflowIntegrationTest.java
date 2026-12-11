package in.th.transitops;

import in.th.transitops.dto.CompleteTripRequest;
import in.th.transitops.dto.DriverRequest;
import in.th.transitops.dto.DriverResponse;
import in.th.transitops.dto.ExpenseSummaryResponse;
import in.th.transitops.dto.FuelLogRequest;
import in.th.transitops.dto.MaintenanceRequest;
import in.th.transitops.dto.MaintenanceResponse;
import in.th.transitops.dto.TripRequest;
import in.th.transitops.dto.TripResponse;
import in.th.transitops.dto.VehicleRequest;
import in.th.transitops.dto.VehicleResponse;
import in.th.transitops.entity.Users;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.LicenseCategory;
import in.th.transitops.enums.ServiceType;
import in.th.transitops.enums.TripLifecycle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.repos.UsersRepository;
import in.th.transitops.service.DriverService;
import in.th.transitops.service.ExpenseService;
import in.th.transitops.service.FuelLogService;
import in.th.transitops.service.MaintenanceService;
import in.th.transitops.service.TripService;
import in.th.transitops.service.VehicleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TransitWorkflowIntegrationTest {

    @Autowired
    private MongoTestCleanup mongoTestCleanup;

    @Autowired
    private UsersRepository usersRepository;
    @Autowired
    private VehicleService vehicleService;
    @Autowired
    private DriverService driverService;
    @Autowired
    private TripService tripService;
    @Autowired
    private MaintenanceService maintenanceService;
    @Autowired
    private FuelLogService fuelLogService;
    @Autowired
    private ExpenseService expenseService;

    @BeforeEach
    void authenticateDemoAdmin() {
        mongoTestCleanup.resetAndSeed();
        Users admin = usersRepository.findByEmail("admin@transitops.local").orElseThrow();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registerDispatchCompleteMaintenanceAndCostWorkflow() {
        VehicleResponse vehicle = vehicleService.create(new VehicleRequest(
                "Integration Truck",
                "HCV",
                new BigDecimal("5000"),
                new BigDecimal("1000"),
                new BigDecimal("2000000"),
                VehicleStatus.AVAILABLE,
                "Test Region",
                "TN-01-ZZ-9999"
        ));

        DriverResponse driver = driverService.create(new DriverRequest(
                "Integration Driver",
                9876543210L,
                90,
                DriverStatus.AVAILABLE,
                "TN0120251234567",
                LicenseCategory.HMV,
                LocalDate.now().plusYears(2)
        ));

        TripResponse trip = tripService.create(new TripRequest(
                "Test Depot",
                "Destination Depot",
                vehicle.id(),
                driver.id(),
                new BigDecimal("1000"),
                new BigDecimal("500")
        ));
        assertThat(trip.lifecycle()).isEqualTo(TripLifecycle.DRAFT);

        tripService.dispatch(trip.id());
        assertThat(vehicleService.get(vehicle.id()).getStatus()).isEqualTo(VehicleStatus.ON_TRIP);
        assertThat(driverService.get(driver.id()).getStatus()).isEqualTo(DriverStatus.ON_TRIP);

        tripService.complete(trip.id(), new CompleteTripRequest(
                new BigDecimal("1500"),
                new BigDecimal("30"),
                new BigDecimal("8000")
        ));
        assertThat(vehicleService.get(vehicle.id()).getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
        assertThat(driverService.get(driver.id()).getStatus()).isEqualTo(DriverStatus.AVAILABLE);
        assertThat(vehicleService.get(vehicle.id()).getOdometer()).isEqualByComparingTo("1500");

        MaintenanceResponse maintenance = maintenanceService.create(new MaintenanceRequest(
                vehicle.id(),
                ServiceType.OIL_CHANGE,
                "Integration oil change",
                new BigDecimal("500"),
                null
        ));
        assertThat(vehicleService.get(vehicle.id()).getStatus()).isEqualTo(VehicleStatus.IN_SHOP);

        maintenanceService.close(maintenance.id(), null);
        assertThat(vehicleService.get(vehicle.id()).getStatus()).isEqualTo(VehicleStatus.AVAILABLE);

        fuelLogService.create(new FuelLogRequest(
                vehicle.id(),
                LocalDate.now(),
                new BigDecimal("40"),
                new BigDecimal("1000"),
                new BigDecimal("1500")
        ));

        ExpenseSummaryResponse summary = expenseService.summary(vehicle.id());
        assertThat(summary.totalOperationalCost()).isEqualByComparingTo("1500");
    }
}
