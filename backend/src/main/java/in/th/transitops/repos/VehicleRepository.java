package in.th.transitops.repos;

import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long>, JpaSpecificationExecutor<Vehicle> {

    long countByStatus(VehicleStatus status);

    List<Vehicle> findByStatus(VehicleStatus status);

    Optional<Vehicle> findByRegId(String regId);

    @Query("SELECT DISTINCT v.type FROM Vehicle v WHERE v.type IS NOT NULL ORDER BY v.type")
    List<String> findDistinctTypes();

    @Query("SELECT DISTINCT v.region FROM Vehicle v WHERE v.region IS NOT NULL AND v.region <> '' ORDER BY v.region")
    List<String> findDistinctRegions();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Vehicle v WHERE v.id = :id")
    Optional<Vehicle> findByIdForUpdate(@Param("id") long id);
}
