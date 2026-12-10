package in.th.transitops.entity;

import in.th.transitops.enums.TripLifecycle;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "trips")
@Getter
@Setter
@NoArgsConstructor
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private long id;

    @NotBlank
    private String source;

    @NotBlank
    private String destination;

    @ManyToOne(targetEntity = Vehicle.class, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    @NotNull
    private Vehicle vehicle;

    @ManyToOne(targetEntity = Driver.class, optional = false)
    @JoinColumn(name = "driver_id", nullable = false)
    @NotNull
    private Driver driver;

    @Column(name = "weight", precision = 12, scale = 2)
    @Positive
    private BigDecimal weight;

    @Column(name = "planned_distance", precision = 12, scale = 2)
    @PositiveOrZero
    private BigDecimal plannedDistance;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle", nullable = false)
    @NotNull
    private TripLifecycle lifecycle = TripLifecycle.DRAFT;

    @Column(name = "final_odometer", precision = 12, scale = 2)
    private BigDecimal finalOdometer;

    @Column(name = "fuel_consumed", precision = 12, scale = 2)
    private BigDecimal fuelConsumed;

    @Column(precision = 14, scale = 2)
    private BigDecimal revenue;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}
