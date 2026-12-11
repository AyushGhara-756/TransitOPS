package in.th.transitops.repos;

import in.th.transitops.entity.MaintenanceLog;
import in.th.transitops.enums.MaintenanceStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface MaintenanceLogRepository extends MongoRepository<MaintenanceLog, Long> {

    List<MaintenanceLog> findByCompanyId(long companyId);

    List<MaintenanceLog> findByCompanyIdAndVehicleId(long companyId, long vehicleId);

    List<MaintenanceLog> findByCompanyIdAndStatus(long companyId, MaintenanceStatus status);

    Optional<MaintenanceLog> findByIdAndCompanyId(long id, long companyId);
}
