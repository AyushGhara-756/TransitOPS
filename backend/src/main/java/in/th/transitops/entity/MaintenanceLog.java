package in.th.transitops.entity;

import in.th.transitops.enums.MaintenanceStatus;
import in.th.transitops.enums.ServiceType;
import jakarta.validation.constraints.NotNull;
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
import java.time.LocalDate;

@Document(collection = "maintenance_logs")
@Getter
@Setter
@NoArgsConstructor
public class MaintenanceLog {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @DocumentReference
    @NotNull
    private Vehicle vehicle;

    private long vehicleId;

    @NotNull
    private ServiceType serviceType;

    private String description;

    @PositiveOrZero
    private BigDecimal cost = BigDecimal.ZERO;

    @NotNull
    private MaintenanceStatus status = MaintenanceStatus.IN_SHOP;

    private LocalDate scheduledDate;

    private Instant openedAt;

    private Instant closedAt;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
        this.vehicleId = vehicle != null ? vehicle.getId() : 0L;
    }
}
