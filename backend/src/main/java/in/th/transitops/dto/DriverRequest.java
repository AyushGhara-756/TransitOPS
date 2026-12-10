package in.th.transitops.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.LicenseCategory;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record DriverRequest(
        @NotBlank(message = "Name is required")
        String name,

        @Positive(message = "Contact must be positive")
        long contact,

        @Max(value = 100, message = "Safety score should be less than or equal to 100")
        @Min(value = 0, message = "Safety score cannot be negative")
        int safetyScore,

        DriverStatus status,

        @NotBlank(message = "License number is required")
        @Pattern(regexp = "^[A-Z]{2}[0-9]{2}[0-9]{4}[0-9]{7}$", message = "Invalid Driving license")
        @JsonAlias("licenseNo")
        String licenseNo,

        @NotNull(message = "License category is required")
        @JsonAlias({"categories", "category"})
        LicenseCategory category,

        @NotNull(message = "License expiry date is required")
        @Future(message = "License expiry date must be in the future")
        @JsonAlias("licenseExpiry")
        LocalDate expiry
) {

    public Driver toEntity() {
        Driver driver = new Driver();
        applyTo(driver);
        if (driver.getStatus() == null) {
            driver.setStatus(DriverStatus.AVAILABLE);
        }
        return driver;
    }

    public void applyTo(Driver driver) {
        if (name != null && !name.isBlank()) {
            driver.setName(name);
        }
        if (Long.toString(contact).length() == 10) {
            driver.setContact(contact);
        }
        driver.setSafetyScore(safetyScore);
        if (status != null) {
            driver.setStatus(status);
        }
        if (licenseNo != null && !licenseNo.isBlank()) {
            driver.setLicenseNo(licenseNo);
        }
        if (category != null) {
            driver.setCategory(category);
        }
        if (expiry != null) {
            driver.setExpiry(expiry);
        }
    }
}
