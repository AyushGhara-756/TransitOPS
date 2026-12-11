package in.th.transitops.repos;

import in.th.transitops.entity.FuelLog;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface FuelLogRepository extends MongoRepository<FuelLog, Long> {

    List<FuelLog> findByCompanyId(long companyId);

    List<FuelLog> findByCompanyIdAndVehicleId(long companyId, long vehicleId);

    Optional<FuelLog> findByIdAndCompanyId(long id, long companyId);
}
