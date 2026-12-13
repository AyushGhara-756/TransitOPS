package in.th.transitops.entity;

import in.th.transitops.enums.TripLifecycle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DocumentReference;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "trips")
@Getter
@Setter
@NoArgsConstructor
public class Trip {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @NotBlank
    private String source;

    @NotBlank
    private String destination;

    @DocumentReference
    @NotNull
    private Vehicle vehicle;

    @Indexed
    private long vehicleId;

    @DocumentReference
    @NotNull
    private Driver driver;

    private long driverId;

    private Double originLat;

    private Double originLon;

    private Double destinationLat;

    private Double destinationLon;

    @Positive
    private BigDecimal weight;

    @PositiveOrZero
    private BigDecimal plannedDistance;

    @NotNull
    private TripLifecycle lifecycle = TripLifecycle.DRAFT;

    private BigDecimal finalOdometer;

    private BigDecimal fuelConsumed;

    private BigDecimal revenue;

    private Instant dispatchedAt;

    private Instant completedAt;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
        this.vehicleId = vehicle != null ? vehicle.getId() : 0L;
    }

    public void setDriver(Driver driver) {
        this.driver = driver;
        this.driverId = driver != null ? driver.getId() : 0L;
    }
}
