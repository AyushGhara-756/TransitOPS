package in.th.transitops.repos;

import in.th.transitops.entity.Vehicle;
import in.th.transitops.enums.VehicleStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends MongoRepository<Vehicle, Long> {

    List<Vehicle> findByCompanyId(long companyId);

    long countByCompanyId(long companyId);

    long countByCompanyIdAndStatus(long companyId, VehicleStatus status);

    List<Vehicle> findByCompanyIdAndStatus(long companyId, VehicleStatus status);

    Optional<Vehicle> findByIdAndCompanyId(long id, long companyId);

    Optional<Vehicle> findByRegIdAndCompanyId(String regId, long companyId);

    boolean existsByIdAndCompanyId(long id, long companyId);
}
