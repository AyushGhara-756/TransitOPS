package in.th.transitops.tracking;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "app.tracking.redis.enabled", havingValue = "false")
public class InMemoryTrackingStateStore implements TrackingStateStore {

    private final Map<Long, VehicleTrackingState> store = new ConcurrentHashMap<>();

    @Override
    public Optional<VehicleTrackingState> findByVehicleId(long vehicleId) {
        return Optional.ofNullable(store.get(vehicleId));
    }

    @Override
    public void save(VehicleTrackingState state) {
        store.put(state.getVehicleId(), state);
    }

    @Override
    public void deleteByVehicleId(long vehicleId) {
        store.remove(vehicleId);
    }

    @Override
    public Set<Long> getActiveVehicleIds() {
        return Collections.unmodifiableSet(store.keySet());
    }

    @Override
    public List<VehicleTrackingState> findAllActiveByCompanyId(long companyId) {
        List<VehicleTrackingState> result = new ArrayList<>();
        for (VehicleTrackingState state : store.values()) {
            if (state.getCompanyId() == companyId) {
                result.add(state);
            }
        }
        return result;
    }
}
