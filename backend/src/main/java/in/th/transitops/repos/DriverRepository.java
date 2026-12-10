package in.th.transitops.repos;

import in.th.transitops.entity.Driver;
import in.th.transitops.enums.DriverStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long>, JpaSpecificationExecutor<Driver> {

    long countByStatus(DriverStatus status);

    List<Driver> findByStatus(DriverStatus status);

    Optional<Driver> findByLicenseNo(String licenseNo);

    List<Driver> findByExpiryBetweenOrderByExpiryAsc(LocalDate from, LocalDate to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Driver d WHERE d.id = :id")
    Optional<Driver> findByIdForUpdate(@Param("id") long id);
}
