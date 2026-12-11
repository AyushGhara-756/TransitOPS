package in.th.transitops.repos;

import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DriverRepository extends MongoRepository<Driver, Long> {

    long countByCompanyIdAndStatus(long companyId, DriverStatus status);

    List<Driver> findByCompanyIdAndStatus(long companyId, DriverStatus status);

    Optional<Driver> findByIdAndCompanyId(long id, long companyId);

    Optional<Driver> findByLicenseNoAndCompanyId(String licenseNo, long companyId);

    List<Driver> findByCompanyIdAndExpiryBetweenOrderByExpiryAsc(long companyId, LocalDate from, LocalDate to);

    List<Driver> findByExpiryBetweenOrderByExpiryAsc(LocalDate from, LocalDate to);
}
