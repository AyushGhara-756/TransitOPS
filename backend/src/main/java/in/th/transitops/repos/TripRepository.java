package in.th.transitops.repos;

import in.th.transitops.entity.Trip;
import in.th.transitops.enums.TripLifecycle;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface TripRepository extends MongoRepository<Trip, Long> {

    List<Trip> findByCompanyId(long companyId);

    List<Trip> findByCompanyIdAndLifecycle(long companyId, TripLifecycle lifecycle);

    long countByCompanyIdAndLifecycle(long companyId, TripLifecycle lifecycle);

    long countByCompanyIdAndDriverId(long companyId, long driverId);

    long countByCompanyIdAndDriverIdAndLifecycle(long companyId, long driverId, TripLifecycle lifecycle);

    Optional<Trip> findByIdAndCompanyId(long id, long companyId);

    Optional<Trip> findFirstByCompanyIdAndVehicleIdAndLifecycleOrderByIdDesc(long companyId, long vehicleId, TripLifecycle lifecycle);

    List<Trip> findByCompanyIdAndLifecycleInOrderByIdDesc(long companyId, List<TripLifecycle> lifecycles);

    List<Trip> findByCompanyIdAndLifecycleOrderByIdDesc(long companyId, TripLifecycle lifecycle, Pageable pageable);

    List<Trip> findByCompanyIdOrderByIdDesc(long companyId, Pageable pageable);
}
