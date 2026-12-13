package in.th.transitops.repos;

import in.th.transitops.entity.TrackingHistoryPoint;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TrackingHistoryRepository extends MongoRepository<TrackingHistoryPoint, Long> {

    List<TrackingHistoryPoint> findByCompanyIdAndTripIdOrderByGpsTimestampAsc(long companyId, long tripId);

    Optional<TrackingHistoryPoint> findFirstByCompanyIdAndTripIdOrderByGpsTimestampDesc(long companyId, long tripId);

    boolean existsByTripIdAndGpsTimestamp(long tripId, Instant gpsTimestamp);
}
