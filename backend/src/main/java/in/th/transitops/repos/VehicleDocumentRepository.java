package in.th.transitops.repos;

import in.th.transitops.entity.VehicleDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleDocumentRepository extends MongoRepository<VehicleDocument, Long> {

    List<VehicleDocument> findByCompanyIdAndVehicleIdOrderByUploadedAtDesc(long companyId, long vehicleId);

    Optional<VehicleDocument> findByIdAndCompanyId(long id, long companyId);
}
