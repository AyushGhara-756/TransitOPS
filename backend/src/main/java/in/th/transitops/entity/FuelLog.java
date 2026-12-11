package in.th.transitops.entity;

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
import java.time.LocalDate;

@Document(collection = "fuel_logs")
@Getter
@Setter
@NoArgsConstructor
public class FuelLog {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @DocumentReference
    @NotNull
    private Vehicle vehicle;

    private long vehicleId;

    @NotNull
    private LocalDate date;

    @Positive
    private BigDecimal liters;

    @PositiveOrZero
    private BigDecimal cost;

    @PositiveOrZero
    private BigDecimal odometer;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
        this.vehicleId = vehicle != null ? vehicle.getId() : 0L;
    }
}
