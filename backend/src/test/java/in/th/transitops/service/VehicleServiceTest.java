package in.th.transitops.service;

import in.th.transitops.dto.VehicleRequest;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.exception.ConflictException;
import in.th.transitops.repos.VehicleRepository;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private Validator validator;

    private VehicleService service;

    @BeforeEach
    void setUp() {
        service = new VehicleService(vehicleRepository, validator);
    }

    @Test
    void creatingDuplicateRegistrationIsRejected() {
        when(vehicleRepository.findByRegId("KA-01-AB-1234"))
                .thenReturn(Optional.of(vehicle(VehicleStatus.AVAILABLE)));

        assertThrows(ConflictException.class, () -> service.create(request("KA-01-AB-1234")));
    }

    @Test
    void retiringVehicleOnTripIsRejected() {
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle(VehicleStatus.ON_TRIP)));

        assertThrows(ConflictException.class, () -> service.retire(1L));
    }

    @Test
    void retiringAvailableVehicleSetsRetired() {
        Vehicle vehicle = vehicle(VehicleStatus.AVAILABLE);
        when(vehicleRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleRepository.save(vehicle)).thenReturn(vehicle);

        assertThat(service.retire(1L).status()).isEqualTo(VehicleStatus.RETIRED);
    }

    private Vehicle vehicle(VehicleStatus status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setRegId("KA-01-AB-1234");
        vehicle.setModel("Tata Ace");
        vehicle.setType("LCV");
        vehicle.setMaxLoad(new BigDecimal("1000"));
        vehicle.setOdometer(BigDecimal.ZERO);
        vehicle.setAcquisitionCost(new BigDecimal("1500000"));
        vehicle.setStatus(status);
        return vehicle;
    }

    private VehicleRequest request(String regId) {
        return new VehicleRequest(
                "Tata Ace",
                "LCV",
                new BigDecimal("1000"),
                BigDecimal.ZERO,
                new BigDecimal("1500000"),
                VehicleStatus.AVAILABLE,
                "South",
                regId
        );
    }
}
