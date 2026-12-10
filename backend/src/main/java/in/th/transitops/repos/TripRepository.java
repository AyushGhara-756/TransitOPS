package in.th.transitops.repos;

import in.th.transitops.entity.Trip;
import in.th.transitops.enums.TripLifecycle;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TripRepository extends JpaRepository<Trip, Long>, JpaSpecificationExecutor<Trip> {

    List<Trip> findByLifecycle(TripLifecycle lifecycle);

    long countByLifecycle(TripLifecycle lifecycle);

    long countByDriverId(long driverId);

    long countByDriverIdAndLifecycle(long driverId, TripLifecycle lifecycle);

    List<Trip> findByLifecycleInOrderByIdDesc(List<TripLifecycle> lifecycles);

    List<Trip> findByLifecycleOrderByIdDesc(TripLifecycle lifecycle, Pageable pageable);

    @Query("SELECT t FROM Trip t ORDER BY t.id DESC")
    List<Trip> findRecent(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Trip t WHERE t.id = :id")
    Optional<Trip> findByIdForUpdate(@Param("id") long id);
}
