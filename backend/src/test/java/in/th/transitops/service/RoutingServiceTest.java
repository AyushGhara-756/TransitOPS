package in.th.transitops.service;

import in.th.transitops.config.TrackingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoutingServiceTest {

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<String> httpResponse;

    private RoutingService routingService;

    @BeforeEach
    void setUp() {
        TrackingProperties properties = new TrackingProperties();
        properties.getRouting().setEnabled(true);
        routingService = new RoutingService(properties, new ObjectMapper(), httpClient);
    }

    @Test
    void parsesOsrmRoadDistanceAndPolylineAndCachesRepeatLookups() throws Exception {
        String osrmJson = """
                {
                  "code": "Ok",
                  "routes": [{
                    "distance": 152400.0,
                    "duration": 10972.8,
                    "geometry": {
                      "type": "LineString",
                      "coordinates": [[77.5946, 12.9716], [78.1000, 13.0100], [80.2707, 13.0827]]
                    }
                  }]
                }
                """;
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(osrmJson);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(httpResponse);

        Optional<RoutingService.RoadRoute> first = routingService.getRoadRoute(12.9716, 77.5946, 13.0827, 80.2707);
        Optional<RoutingService.RoadRoute> second = routingService.getRoadRoute(12.9716, 77.5946, 13.0827, 80.2707);

        assertThat(first).isPresent();
        assertThat(first.get().distanceKm()).isEqualTo(152.4);
        assertThat(first.get().polyline()).hasSize(3);
        assertThat(first.get().polyline().get(0).lat()).isEqualTo(12.9716);
        assertThat(second).isPresent();
        verify(httpClient, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));

        Instant now = Instant.parse("2026-12-13T08:00:00Z");
        Instant eta = routingService.estimateEta(152.4, 60.0, 10972.8, now);
        assertThat(eta).isAfter(now);
    }

    @Test
    void returnsEmptyGracefullyWhenOsrmFails() throws Exception {
        when(httpResponse.statusCode()).thenReturn(503);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(httpResponse);

        Optional<RoutingService.RoadRoute> result = routingService.getRoadRoute(12.9716, 77.5946, 13.0827, 80.2707);
        assertThat(result).isEmpty();
    }
}
