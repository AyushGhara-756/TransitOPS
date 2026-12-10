package in.th.transitops.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record VehicleRequest(
        @NotBlank(message = "Model is required")
        @JsonAlias("makeModel")
        String model,

        @NotBlank(message = "Type is required")
        String type,

        @PositiveOrZero(message = "Max load must be zero or positive")
        @JsonAlias("capacityKg")
        BigDecimal maxLoad,

        @PositiveOrZero(message = "Odometer must be zero or positive")
        BigDecimal odometer,

        @PositiveOrZero(message = "Acquisition cost must be zero or positive")
        @JsonAlias("avgCost")
        BigDecimal acquisitionCost,

        VehicleStatus status,

        String region,

        @NotBlank(message = "Registration id is required")
        @Pattern(regexp = "^[A-Z]{2}-[0-9]{2}-[A-Z]{2}-[0-9]{4}$", message = "Invalid Registration id")
        @JsonAlias("regNo")
        String regId
) {

    public Vehicle toEntity() {
        Vehicle vehicle = new Vehicle();
        applyTo(vehicle);
        if (vehicle.getStatus() == null) {
            vehicle.setStatus(VehicleStatus.AVAILABLE);
        }
        return vehicle;
    }

    public void applyTo(Vehicle vehicle) {
        vehicle.setModel(model);
        vehicle.setType(type);
        vehicle.setMaxLoad(valueOrZero(maxLoad));
        vehicle.setOdometer(valueOrZero(odometer));
        vehicle.setAcquisitionCost(valueOrZero(acquisitionCost));
        if (status != null) {
            vehicle.setStatus(status);
        }
        vehicle.setRegion(region);
        vehicle.setRegId(regId);
    }

    private static BigDecimal valueOrZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
