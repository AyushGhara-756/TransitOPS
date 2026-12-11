package in.th.transitops.entity;

import com.opencsv.bean.CsvDate;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.LicenseCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;

@Document(collection = "drivers")
@CompoundIndex(name = "company_license_idx", def = "{'companyId': 1, 'licenseNo': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Driver {

    @Id
    private long id;

    @Indexed
    private long companyId;

    @NotBlank
    private String name;

    @Positive
    private long contact;

    @Max(value = 100, message = "Safety score should be less than or equal to 100")
    @Min(value = 0, message = "Safety score cannot be negative")
    private int safetyScore;

    private DriverStatus status = DriverStatus.AVAILABLE;

    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}[0-9]{2}[0-9]{4}[0-9]{7}$", message = "Invalid Driving license")
    private String licenseNo;

    private LicenseCategory category;

    @CsvDate("dd-MM-yyyy")
    @NotNull
    private LocalDate expiry;

    public void setCompany(Company company) {
        this.companyId = company != null ? company.getId() : 0L;
    }
}
