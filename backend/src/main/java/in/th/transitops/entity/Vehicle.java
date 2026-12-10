package in.th.transitops.entity;

import in.th.transitops.enums.VehicleStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(
        name = "vehicles",
        uniqueConstraints = @UniqueConstraint(columnNames = {"registration_id"})
)
@Getter
@Setter
@NoArgsConstructor
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private long id;

    @NotBlank
    private String model;

    @NotBlank
    private String type;

    @Column(name = "max_load", precision = 12, scale = 2)
    @PositiveOrZero
    private BigDecimal maxLoad;

    @Column(precision = 12, scale = 2)
    @PositiveOrZero
    private BigDecimal odometer;

    @Column(name = "acquisition_cost", precision = 14, scale = 2)
    @PositiveOrZero
    private BigDecimal acquisitionCost;

    @Enumerated(EnumType.STRING)
    private VehicleStatus status = VehicleStatus.AVAILABLE;

    @Column(name = "region")
    private String region;

    @Column(name = "registration_id", unique = true, nullable = false, length = 15)
    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}-[0-9]{2}-[A-Z]{2}-[0-9]{4}$", message = "Invalid Registration id")
    private String regId;
}
