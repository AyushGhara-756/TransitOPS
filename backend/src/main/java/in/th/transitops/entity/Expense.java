package in.th.transitops.entity;

import in.th.transitops.enums.ExpenseType;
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
import java.time.LocalDate;

@Document(collection = "expenses")
@Getter
@Setter
@NoArgsConstructor
public class Expense {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @DocumentReference
    private Vehicle vehicle;

    private Long vehicleId;

    @DocumentReference
    private Trip trip;

    @DocumentReference
    private MaintenanceLog maintenanceLog;

    @NotNull
    private ExpenseType type = ExpenseType.OTHER;

    @NotNull
    @PositiveOrZero
    private BigDecimal amount;

    @NotNull
    private LocalDate date;

    private String description;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
        this.vehicleId = vehicle != null ? vehicle.getId() : null;
    }
}
