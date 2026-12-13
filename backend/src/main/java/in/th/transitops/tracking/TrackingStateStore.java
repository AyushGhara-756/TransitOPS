package in.th.transitops.tracking;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface TrackingStateStore {

    String KEY_PREFIX = "tracking:vehicle:";
    String ACTIVE_SET_KEY = "tracking:active-vehicles";

    Optional<VehicleTrackingState> findByVehicleId(long vehicleId);

    void save(VehicleTrackingState state);

    void deleteByVehicleId(long vehicleId);

    Set<Long> getActiveVehicleIds();

    List<VehicleTrackingState> findAllActiveByCompanyId(long companyId);
}
