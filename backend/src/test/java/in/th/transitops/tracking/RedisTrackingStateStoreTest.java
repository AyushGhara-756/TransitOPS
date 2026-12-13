package in.th.transitops.tracking;

import in.th.transitops.config.TrackingProperties;
import in.th.transitops.enums.VehicleTrackingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisTrackingStateStoreTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private SetOperations<String, String> setOperations;

    private RedisTrackingStateStore store;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(redisTemplate.opsForSet()).thenReturn(setOperations);
        store = new RedisTrackingStateStore(redisTemplate, new ObjectMapper(), new TrackingProperties());
    }

    @Test
    void writesLatestStateWithExpectedKeyAndTtlAndReadsFromRedis() {
        VehicleTrackingState state = new VehicleTrackingState();
        state.setVehicleId(77L);
        state.setCompanyId(2L);
        state.setLatitude(12.9716);
        state.setLongitude(77.5946);
        state.setSpeed(48.0);
        state.setTrackingStatus(VehicleTrackingStatus.MOVING);
        state.setLastGpsTimestamp(Instant.parse("2026-12-13T08:00:00Z"));

        store.save(state);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(eq("tracking:vehicle:77"), jsonCaptor.capture(), eq(Duration.ofHours(24)));
        verify(setOperations).add("tracking:active-vehicles", "77");

        when(setOperations.members("tracking:active-vehicles")).thenReturn(Set.of("77"));
        assertThat(store.getActiveVehicleIds()).contains(77L);

        when(valueOperations.get("tracking:vehicle:77")).thenReturn(jsonCaptor.getValue());
        Optional<VehicleTrackingState> loaded = store.findByVehicleId(77L);
        assertThat(loaded).isPresent();
        assertThat(loaded.get().getSpeed()).isEqualTo(48.0);
    }
}
