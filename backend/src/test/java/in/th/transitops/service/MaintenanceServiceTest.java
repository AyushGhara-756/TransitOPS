package in.th.transitops.service;

import in.th.transitops.dto.CloseMaintenanceRequest;
import in.th.transitops.dto.MaintenanceRequest;
import in.th.transitops.dto.MaintenanceResponse;
import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.MaintenanceStatus;
import in.th.transitops.enums.ServiceType;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.repos.MaintenanceLogRepository;
import in.th.transitops.repos.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceServiceTest {

    @Mock
    private MaintenanceLogRepository maintenanceLogRepository;
    @Mock
    private VehicleRepository vehicleRepository;

    private MaintenanceService service;

    @BeforeEach
    void setUp() {
        service = new MaintenanceService(maintenanceLogRepository, vehicleRepository);
    }

    @Test
    void creatingActiveMaintenanceSetsVehicleInShop() {
        Vehicle vehicle = vehicle(VehicleStatus.AVAILABLE);
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleRepository.save(vehicle)).thenReturn(vehicle);
        when(maintenanceLogRepository.save(any(MaintenanceLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MaintenanceResponse response = service.create(request());

        assertThat(vehicle.getStatus()).isEqualTo(VehicleStatus.IN_SHOP);
        assertThat(response.status()).isEqualTo(MaintenanceStatus.IN_SHOP);
    }

    @Test
    void creatingMaintenanceForVehicleOnTripIsRejected() {
        when(vehicleRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(vehicle(VehicleStatus.ON_TRIP)));

        assertThrows(ConflictException.class, () -> service.create(request()));
    }

    @Test
    void closingMaintenanceRestoresAvailableVehicle() {
        MaintenanceLog log = log(MaintenanceStatus.IN_SHOP);
        Vehicle vehicle = vehicle(VehicleStatus.IN_SHOP);
        log.setVehicle(vehicle);
        when(maintenanceLogRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(log));
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleRepository.save(vehicle)).thenReturn(vehicle);
        when(maintenanceLogRepository.save(log)).thenReturn(log);

        MaintenanceResponse response = service.close(1L, new CloseMaintenanceRequest(new BigDecimal("750")));

        assertThat(response.status()).isEqualTo(MaintenanceStatus.COMPLETED);
        assertThat(vehicle.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
        assertThat(log.getClosedAt()).isNotNull();
        assertThat(log.getCost()).isEqualByComparingTo("750");
    }

    @Test
    void closingMaintenanceKeepsRetiredVehicleRetired() {
        MaintenanceLog log = log(MaintenanceStatus.IN_SHOP);
        Vehicle vehicle = vehicle(VehicleStatus.RETIRED);
        log.setVehicle(vehicle);
        when(maintenanceLogRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(log));
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(maintenanceLogRepository.save(log)).thenReturn(log);

        service.close(1L, null);

        assertThat(vehicle.getStatus()).isEqualTo(VehicleStatus.RETIRED);
    }

    @Test
    void closingAlreadyCompletedMaintenanceIsRejected() {
        when(maintenanceLogRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(log(MaintenanceStatus.COMPLETED)));

        assertThrows(ConflictException.class, () -> service.close(1L, null));
    }

    private MaintenanceRequest request() {
        return new MaintenanceRequest(
                1L,
                ServiceType.OIL_CHANGE,
                "Routine oil change",
                new BigDecimal("500"),
                null
        );
    }

    private MaintenanceLog log(MaintenanceStatus status) {
        MaintenanceLog log = new MaintenanceLog();
        log.setId(1L);
        log.setServiceType(ServiceType.OIL_CHANGE);
        log.setCost(new BigDecimal("500"));
        log.setStatus(status);
        return log;
    }

    private Vehicle vehicle(VehicleStatus status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setRegId("KA-01-AB-1234");
        vehicle.setModel("Tata Ace");
        vehicle.setStatus(status);
        return vehicle;
    }
}
