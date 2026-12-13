package in.th.transitops.tracking;

import in.th.transitops.config.TrackingProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.tracking.redis.enabled", havingValue = "true", matchIfMissing = true)
public class RedisTrackingStateStore implements TrackingStateStore {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final TrackingProperties trackingProperties;

    private final Map<Long, VehicleTrackingState> fallbackCache = new ConcurrentHashMap<>();

    @Override
    public Optional<VehicleTrackingState> findByVehicleId(long vehicleId) {
        String key = KEY_PREFIX + vehicleId;
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw != null && !raw.isBlank()) {
                VehicleTrackingState state = objectMapper.readValue(raw, VehicleTrackingState.class);
                fallbackCache.put(vehicleId, state);
                return Optional.of(state);
            }
            if (Boolean.FALSE.equals(redisTemplate.hasKey(key))) {
                redisTemplate.opsForSet().remove(ACTIVE_SET_KEY, String.valueOf(vehicleId));
                fallbackCache.remove(vehicleId);
                return Optional.empty();
            }
        } catch (Exception ex) {
            log.warn("Redis read failed for {}, using in-memory fallback: {}", key, ex.getMessage());
        }
        return Optional.ofNullable(fallbackCache.get(vehicleId));
    }

    @Override
    public void save(VehicleTrackingState state) {
        long vehicleId = state.getVehicleId();
        fallbackCache.put(vehicleId, state);
        String key = KEY_PREFIX + vehicleId;
        try {
            String json = objectMapper.writeValueAsString(state);
            Duration ttl = Duration.ofHours(Math.max(1, trackingProperties.getRedisTtlHours()));
            redisTemplate.opsForValue().set(key, json, ttl);
            redisTemplate.opsForSet().add(ACTIVE_SET_KEY, String.valueOf(vehicleId));
        } catch (Exception ex) {
            log.warn("Redis write failed for {}, kept in fallback cache: {}", key, ex.getMessage());
        }
    }

    @Override
    public void deleteByVehicleId(long vehicleId) {
        fallbackCache.remove(vehicleId);
        String key = KEY_PREFIX + vehicleId;
        try {
            redisTemplate.delete(key);
            redisTemplate.opsForSet().remove(ACTIVE_SET_KEY, String.valueOf(vehicleId));
        } catch (Exception ex) {
            log.warn("Redis delete failed for {}: {}", key, ex.getMessage());
        }
    }

    @Override
    public Set<Long> getActiveVehicleIds() {
        try {
            Set<String> members = redisTemplate.opsForSet().members(ACTIVE_SET_KEY);
            if (members != null) {
                Set<Long> ids = ConcurrentHashMap.newKeySet();
                for (String member : members) {
                    try {
                        ids.add(Long.parseLong(member));
                    } catch (NumberFormatException ignored) {
                    }
                }
                ids.addAll(fallbackCache.keySet());
                return ids;
            }
        } catch (Exception ex) {
            log.warn("Redis active-vehicles read failed, using fallback keys: {}", ex.getMessage());
        }
        return Collections.unmodifiableSet(fallbackCache.keySet());
    }

    @Override
    public List<VehicleTrackingState> findAllActiveByCompanyId(long companyId) {
        List<VehicleTrackingState> result = new ArrayList<>();
        for (Long vehicleId : getActiveVehicleIds()) {
            findByVehicleId(vehicleId)
                    .filter(state -> state.getCompanyId() == companyId)
                    .ifPresent(result::add);
        }
        return result;
    }
}
