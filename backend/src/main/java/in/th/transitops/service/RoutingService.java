package in.th.transitops.service;

import in.th.transitops.config.TrackingProperties;
import in.th.transitops.dto.RoutePointDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class RoutingService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final int MAX_CACHE_ENTRIES = 500;

    private final TrackingProperties trackingProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Map<String, CachedRoute> routeCache = new ConcurrentHashMap<>();

    @Autowired
    public RoutingService(TrackingProperties trackingProperties, ObjectMapper objectMapper) {
        this(
                trackingProperties,
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofMillis(Math.max(500, trackingProperties.getRouting().getTimeoutMs())))
                        .build()
        );
    }

    RoutingService(TrackingProperties trackingProperties, ObjectMapper objectMapper, HttpClient httpClient) {
        this.trackingProperties = trackingProperties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public record RoadRoute(double distanceKm, double durationSeconds, List<RoutePointDto> polyline) {
    }

    private record CachedRoute(RoadRoute route, Instant cachedAt) {
        boolean isExpired(Instant now) {
            return cachedAt.plus(CACHE_TTL).isBefore(now);
        }
    }

    public Optional<RoadRoute> getRoadRoute(double fromLat, double fromLon, double toLat, double toLon) {
        String key = cacheKey(fromLat, fromLon, toLat, toLon);
        Instant now = Instant.now();
        CachedRoute cached = routeCache.get(key);
        if (cached != null && !cached.isExpired(now)) {
            return Optional.of(cached.route());
        }

        if (!trackingProperties.getRouting().isEnabled()) {
            return Optional.empty();
        }

        try {
            Optional<RoadRoute> fetched = fetchFromOsrm(fromLat, fromLon, toLat, toLon);
            fetched.ifPresent(route -> {
                if (routeCache.size() >= MAX_CACHE_ENTRIES) {
                    routeCache.clear();
                }
                routeCache.put(key, new CachedRoute(route, now));
            });
            return fetched;
        } catch (Exception ex) {
            log.warn("OSRM road route lookup failed ({},{} -> {},{}): {}", fromLat, fromLon, toLat, toLon, ex.getMessage());
            return Optional.empty();
        }
    }

    protected Optional<RoadRoute> fetchFromOsrm(double fromLat, double fromLon, double toLat, double toLon) throws Exception {
        String baseUrl = trackingProperties.getRouting().getOsrmBaseUrl().replaceAll("/+$", "");
        String url = String.format(
                Locale.ROOT,
                "%s/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                baseUrl, fromLon, fromLat, toLon, toLat
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofMillis(Math.max(500, trackingProperties.getRouting().getTimeoutMs())))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("OSRM returned HTTP {} for {}", response.statusCode(), url);
            return Optional.empty();
        }

        JsonNode root = objectMapper.readTree(response.body());
        if (!"Ok".equalsIgnoreCase(root.path("code").asString(""))) {
            return Optional.empty();
        }
        JsonNode routes = root.path("routes");
        if (!routes.isArray() || routes.isEmpty()) {
            return Optional.empty();
        }

        JsonNode primary = routes.get(0);
        double distanceKm = Math.max(0.0, primary.path("distance").asDouble(0.0) / 1000.0);
        double durationSeconds = Math.max(0.0, primary.path("duration").asDouble(0.0));

        List<RoutePointDto> polyline = new ArrayList<>();
        JsonNode coords = primary.path("geometry").path("coordinates");
        if (coords.isArray()) {
            for (JsonNode point : coords) {
                if (point.isArray() && point.size() >= 2) {
                    double lon = point.get(0).asDouble();
                    double lat = point.get(1).asDouble();
                    polyline.add(new RoutePointDto(lat, lon));
                }
            }
        }
        return Optional.of(new RoadRoute(distanceKm, durationSeconds, polyline));
    }

    public Instant estimateEta(double remainingRoadDistanceKm, double currentSpeedKmh, Double osrmDurationSeconds, Instant referenceTime) {
        if (remainingRoadDistanceKm <= 0.05) {
            return referenceTime;
        }
        double speedEstimateKmh;
        if (osrmDurationSeconds != null && osrmDurationSeconds > 0) {
            double osrmAvgKmh = remainingRoadDistanceKm / (osrmDurationSeconds / 3600.0);
            if (currentSpeedKmh >= 10.0 && currentSpeedKmh <= 120.0) {
                speedEstimateKmh = (0.4 * currentSpeedKmh) + (0.6 * clampSpeed(osrmAvgKmh));
            } else {
                speedEstimateKmh = clampSpeed(osrmAvgKmh);
            }
        } else {
            double defaultSpeed = trackingProperties.getRouting().getDefaultSpeedKmh();
            speedEstimateKmh = (currentSpeedKmh >= 10.0 && currentSpeedKmh <= 120.0)
                    ? (0.5 * currentSpeedKmh) + (0.5 * defaultSpeed)
                    : defaultSpeed;
        }
        long remainingSeconds = Math.round((remainingRoadDistanceKm / Math.max(15.0, speedEstimateKmh)) * 3600.0);
        return referenceTime.plusSeconds(Math.max(0L, remainingSeconds));
    }

    private double clampSpeed(double speedKmh) {
        return Math.max(15.0, Math.min(110.0, speedKmh));
    }

    private String cacheKey(double fromLat, double fromLon, double toLat, double toLon) {
        return String.format(Locale.ROOT, "%.3f,%.3f->%.3f,%.3f", fromLat, fromLon, toLat, toLon);
    }
}
