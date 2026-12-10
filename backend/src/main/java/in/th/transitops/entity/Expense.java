package in.th.transitops.entity;

import in.th.transitops.enums.ExpenseType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "expenses")
@Getter
@Setter
@NoArgsConstructor
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(targetEntity = Vehicle.class)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(targetEntity = Trip.class)
    @JoinColumn(name = "trip_id")
    private Trip trip;

    @ManyToOne(targetEntity = MaintenanceLog.class)
    @JoinColumn(name = "maintenance_log_id")
    private MaintenanceLog maintenanceLog;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @NotNull
    private ExpenseType type = ExpenseType.OTHER;

    @Column(precision = 12, scale = 2, nullable = false)
    @NotNull
    @PositiveOrZero
    private BigDecimal amount;

    @Column(nullable = false)
    @NotNull
    private LocalDate date;

    @Column(length = 500)
    private String description;
}
