package in.th.transitops.config;

import in.th.transitops.entity.Company;
import in.th.transitops.entity.Driver;
import in.th.transitops.entity.Role;
import in.th.transitops.entity.Users;
import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.DriverStatus;
import in.th.transitops.enums.LicenseCategory;
import in.th.transitops.enums.Roles;
import in.th.transitops.enums.VehicleStatus;
import in.th.transitops.repos.CompanyRepository;
import in.th.transitops.repos.DriverRepository;
import in.th.transitops.repos.RoleRepository;
import in.th.transitops.repos.UsersRepository;
import in.th.transitops.repos.VehicleRepository;
import in.th.transitops.service.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    public static final String DEMO_COMPANY_CODE = "TOPS-DEMO";

    private final CompanyRepository companyRepository;
    private final UsersRepository usersRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final SettingsService settingsService;

    @Override
    public void run(String... args) {
        if (roleRepository.count() == 0) {
            for (Roles role : Roles.values()) {
                roleRepository.save(new Role(role.name(), role.name().replace('_', ' ')));
            }
        }

        Company demoCompany = companyRepository.findByCompanyCode(DEMO_COMPANY_CODE)
                .orElseGet(() -> {
                    Company company = new Company();
                    company.setName("TransitOps Demo");
                    company.setCompanyCode(DEMO_COMPANY_CODE);
                    company.setContactEmail("admin@transitops.local");
                    return companyRepository.save(company);
                });

        settingsService.initForCompany(demoCompany);

        if (usersRepository.count() == 0) {
            Users admin = new Users();
            admin.setName("Fleet Admin");
            admin.setEmail("admin@transitops.local");
            admin.setPassword(passwordEncoder.encode("Admin@123"));
            admin.setRole(Roles.FLEET_MANAGER);
            admin.setCompany(demoCompany);
            usersRepository.save(admin);
        }

        if (vehicleRepository.count() == 0) {
            vehicleRepository.save(vehicle(demoCompany, "KA-01-AB-1234", "Tata Ace", "LCV", "600", "42000", "South"));
            vehicleRepository.save(vehicle(demoCompany, "KA-02-CD-5678", "Ashok Leyland 1616", "HCV", "16000", "128000", "South"));
            vehicleRepository.save(vehicle(demoCompany, "MH-12-EF-9012", "Mahindra Blazo", "HCV", "25000", "96000", "West"));
        }

        if (driverRepository.count() == 0) {
            driverRepository.save(driver(demoCompany, "Ravi Kumar", "KA0120231234567", LicenseCategory.HMV, "9000000001", 92));
            driverRepository.save(driver(demoCompany, "Suresh Patil", "MH1220247654321", LicenseCategory.TRANS, "9000000002", 88));
        }
    }

    private Vehicle vehicle(
            Company company,
            String regId,
            String model,
            String type,
            String maxLoad,
            String odometer,
            String region
    ) {
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setRegId(regId);
        vehicle.setModel(model);
        vehicle.setType(type);
        vehicle.setMaxLoad(new BigDecimal(maxLoad));
        vehicle.setOdometer(new BigDecimal(odometer));
        vehicle.setAcquisitionCost(new BigDecimal("1800000"));
        vehicle.setStatus(VehicleStatus.AVAILABLE);
        vehicle.setRegion(region);
        return vehicle;
    }

    private Driver driver(
            Company company,
            String name,
            String licenseNo,
            LicenseCategory category,
            String contact,
            int safetyScore
    ) {
        Driver driver = new Driver();
        driver.setCompany(company);
        driver.setName(name);
        driver.setLicenseNo(licenseNo);
        driver.setCategory(category);
        driver.setContact(Long.parseLong(contact));
        driver.setSafetyScore(safetyScore);
        driver.setStatus(DriverStatus.AVAILABLE);
        driver.setExpiry(LocalDate.now().plusYears(3));
        return driver;
    }
}
