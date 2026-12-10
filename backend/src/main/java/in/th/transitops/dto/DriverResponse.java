package in.th.transitops.dto;

import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.LicenseCategory;

import java.time.LocalDate;

public record DriverResponse(
        long id,
        String name,
        long contact,
        int safetyScore,
        DriverStatus status,
        String licenseNo,
        LicenseCategory category,
        LocalDate expiry,
        int tripCompletionPct
) {

    public static DriverResponse fromEntity(Driver driver) {
        return fromEntity(driver, 100);
    }

    public static DriverResponse fromEntity(Driver driver, int tripCompletionPct) {
        return new DriverResponse(
                driver.getId(),
                driver.getName(),
                driver.getContact(),
                driver.getSafetyScore(),
                driver.getStatus(),
                driver.getLicenseNo(),
                driver.getCategory(),
                driver.getExpiry(),
                tripCompletionPct
        );
    }
}
