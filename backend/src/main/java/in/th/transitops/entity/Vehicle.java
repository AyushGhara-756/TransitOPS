package in.th.transitops.entity;

import in.th.transitops.enums.VehicleStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document(collection = "vehicles")
@CompoundIndex(name = "company_reg_idx", def = "{'companyId': 1, 'regId': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Vehicle {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @NotBlank
    private String model;

    @NotBlank
    private String type;

    @PositiveOrZero
    private BigDecimal maxLoad;

    @PositiveOrZero
    private BigDecimal odometer;

    @PositiveOrZero
    private BigDecimal acquisitionCost;

    private VehicleStatus status = VehicleStatus.AVAILABLE;

    private String region;

    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}-[0-9]{2}-[A-Z]{2}-[0-9]{4}$", message = "Invalid Registration id")
    private String regId;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }
}
