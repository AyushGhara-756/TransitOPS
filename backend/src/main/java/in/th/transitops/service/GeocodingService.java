package in.th.transitops.service;

import in.th.transitops.config.TrackingProperties;
import in.th.transitops.dto.GeoContextDto;
import in.th.transitops.dto.RoutePointDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class GeocodingService {

    private static final Duration REVERSE_CACHE_TTL = Duration.ofMinutes(15);
    private static final Map<String, RoutePointDto> KNOWN_PLACES = Map.ofEntries(
            Map.entry("bengaluru", new RoutePointDto(12.9716, 77.5946)),
            Map.entry("bangalore", new RoutePointDto(12.9716, 77.5946)),
            Map.entry("chennai", new RoutePointDto(13.0827, 80.2707)),
            Map.entry("mumbai", new RoutePointDto(19.0760, 72.8777)),
            Map.entry("pune", new RoutePointDto(18.5204, 73.8567)),
            Map.entry("hyderabad", new RoutePointDto(17.3850, 78.4867)),
            Map.entry("delhi", new RoutePointDto(28.6139, 77.2090)),
            Map.entry("new delhi", new RoutePointDto(28.6139, 77.2090)),
            Map.entry("ahmedabad", new RoutePointDto(23.0225, 72.5714)),
            Map.entry("kolkata", new RoutePointDto(22.5726, 88.3639)),
            Map.entry("jaipur", new RoutePointDto(26.9124, 75.7873)),
            Map.entry("surat", new RoutePointDto(21.1702, 72.8311)),
            Map.entry("central depot", new RoutePointDto(12.9716, 77.5946)),
            Map.entry("depot a", new RoutePointDto(12.9716, 77.5946)),
            Map.entry("depot b", new RoutePointDto(13.0827, 80.2707)),
            Map.entry("south", new RoutePointDto(12.9716, 77.5946)),
            Map.entry("west", new RoutePointDto(19.0760, 72.8777)),
            Map.entry("north", new RoutePointDto(28.6139, 77.2090)),
            Map.entry("east", new RoutePointDto(22.5726, 88.3639))
    );

    private final TrackingProperties trackingProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private final Map<String, RoutePointDto> forwardCache = new ConcurrentHashMap<>();
    private final Map<String, CachedReverseGeo> reverseCache = new ConcurrentHashMap<>();

    @Autowired
    public GeocodingService(TrackingProperties trackingProperties, ObjectMapper objectMapper) {
        this(
                trackingProperties,
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofMillis(Math.max(500, trackingProperties.getGeocoding().getTimeoutMs())))
                        .build()
        );
    }

    GeocodingService(TrackingProperties trackingProperties, ObjectMapper objectMapper, HttpClient httpClient) {
        this.trackingProperties = trackingProperties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    private record CachedReverseGeo(String city, String region, String landmark, Instant cachedAt) {
        boolean isExpired(Instant now) {
            return cachedAt.plus(REVERSE_CACHE_TTL).isBefore(now);
        }
    }

    public Optional<RoutePointDto> resolvePlaceCoordinates(String placeName) {
        if (placeName == null || placeName.isBlank()) {
            return Optional.empty();
        }
        String normalized = placeName.trim().toLowerCase(Locale.ROOT);
        RoutePointDto known = KNOWN_PLACES.get(normalized);
        if (known != null) {
            return Optional.of(known);
        }
        for (Map.Entry<String, RoutePointDto> entry : KNOWN_PLACES.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                return Optional.of(entry.getValue());
            }
        }
        RoutePointDto cached = forwardCache.get(normalized);
        if (cached != null) {
            return Optional.of(cached);
        }
        if (!trackingProperties.getGeocoding().isEnabled()) {
            return Optional.empty();
        }
        try {
            String baseUrl = trackingProperties.getGeocoding().getNominatimBaseUrl().replaceAll("/+$", "");
            String query = URLEncoder.encode(placeName.trim(), StandardCharsets.UTF_8);
            String url = baseUrl + "/search?q=" + query + "&format=json&limit=1";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", trackingProperties.getGeocoding().getUserAgent())
                    .timeout(Duration.ofMillis(Math.max(500, trackingProperties.getGeocoding().getTimeoutMs())))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode array = objectMapper.readTree(response.body());
                if (array.isArray() && !array.isEmpty()) {
                    JsonNode first = array.get(0);
                    double lat = Double.parseDouble(first.path("lat").asString("0"));
                    double lon = Double.parseDouble(first.path("lon").asString("0"));
                    RoutePointDto coords = new RoutePointDto(lat, lon);
                    forwardCache.put(normalized, coords);
                    return Optional.of(coords);
                }
            }
        } catch (Exception ex) {
            log.warn("Forward geocoding failed for '{}': {}", placeName, ex.getMessage());
        }
        return Optional.empty();
    }

    public GeoContextDto reverseGeocode(double lat, double lon, String origin, String destination) {
        String key = String.format(Locale.ROOT, "%.2f,%.2f", lat, lon);
        Instant now = Instant.now();
        CachedReverseGeo cached = reverseCache.get(key);
        if (cached != null && !cached.isExpired(now)) {
            return new GeoContextDto(cached.city(), cached.region(), cached.landmark(), origin, destination);
        }

        if (trackingProperties.getGeocoding().isEnabled()) {
            try {
                String baseUrl = trackingProperties.getGeocoding().getNominatimBaseUrl().replaceAll("/+$", "");
                String url = String.format(
                        Locale.ROOT,
                        "%s/reverse?lat=%.6f&lon=%.6f&format=jsonv2&zoom=14",
                        baseUrl, lat, lon
                );
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("User-Agent", trackingProperties.getGeocoding().getUserAgent())
                        .timeout(Duration.ofMillis(Math.max(500, trackingProperties.getGeocoding().getTimeoutMs())))
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    JsonNode root = objectMapper.readTree(response.body());
                    JsonNode address = root.path("address");
                    String city = firstNonBlank(
                            address.path("city").asString(null),
                            address.path("town").asString(null),
                            address.path("village").asString(null),
                            address.path("municipality").asString(null)
                    );
                    String region = firstNonBlank(
                            address.path("state_district").asString(null),
                            address.path("county").asString(null),
                            address.path("state").asString(null)
                    );
                    String landmark = firstNonBlank(
                            address.path("road").asString(null),
                            address.path("suburb").asString(null),
                            address.path("neighbourhood").asString(null),
                            address.path("amenity").asString(null),
                            root.path("name").asString(null)
                    );
                    reverseCache.put(key, new CachedReverseGeo(city, region, landmark, now));
                    return new GeoContextDto(city, region, landmark, origin, destination);
                }
            } catch (Exception ex) {
                log.warn("Reverse geocoding failed for ({}, {}): {}", lat, lon, ex.getMessage());
            }
        }

        // Local geofence fallback against known hubs when external geocoding is disabled/unavailable
        String nearestKnown = findNearestKnownHub(lat, lon);
        return new GeoContextDto(
                nearestKnown,
                nearestKnown != null ? "Transit Corridor" : null,
                nearestKnown != null ? "Near " + nearestKnown : String.format(Locale.ROOT, "%.4f, %.4f", lat, lon),
                origin,
                destination
        );
    }

    private String findNearestKnownHub(double lat, double lon) {
        String bestName = null;
        double bestDistKm = 25.0; // 25 km geofence radius
        for (Map.Entry<String, RoutePointDto> entry : KNOWN_PLACES.entrySet()) {
            double dKm = in.th.transitops.utils.GeoUtils.haversineKm(lat, lon, entry.getValue().lat(), entry.getValue().lon());
            if (dKm <= bestDistKm) {
                bestDistKm = dKm;
                bestName = capitalize(entry.getKey());
            }
        }
        return bestName;
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate;
            }
        }
        return null;
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
