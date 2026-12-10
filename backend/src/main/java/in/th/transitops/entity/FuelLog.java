package in.th.transitops.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "fuel_logs")
@Getter
@Setter
@NoArgsConstructor
public class FuelLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(targetEntity = Vehicle.class, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    @NotNull
    private Vehicle vehicle;

    @Column(nullable = false)
    @NotNull
    private LocalDate date;

    @Column(precision = 12, scale = 2)
    @Positive
    private BigDecimal liters;

    @Column(precision = 12, scale = 2)
    @PositiveOrZero
    private BigDecimal cost;

    @Column(precision = 12, scale = 2)
    @PositiveOrZero
    private BigDecimal odometer;
}
