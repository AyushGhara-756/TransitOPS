package in.th.transitops.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.tracking")
public class TrackingProperties {

    private long redisTtlHours = 24;
    private long staleThresholdMinutes = 15;
    private long staleCheckIntervalMs = 30_000;
    private RedisProperties redis = new RedisProperties();
    private HaltProperties halt = new HaltProperties();
    private RoutingProperties routing = new RoutingProperties();
    private GeocodingProperties geocoding = new GeocodingProperties();
    private HistoryProperties history = new HistoryProperties();
    private ProgressProperties progress = new ProgressProperties();

    @Getter
    @Setter
    public static class RedisProperties {
        private boolean enabled = true;
        private boolean sslVerifyPeer = true;
    }

    @Getter
    @Setter
    public static class HaltProperties {
        private double maxSpeedKmh = 3.0;
        private double radiusMeters = 35.0;
        private int minConsecutiveUpdates = 3;
        private double resumeSpeedKmh = 5.0;
        private double resumeDistanceMeters = 60.0;
    }

    @Getter
    @Setter
    public static class RoutingProperties {
        private boolean enabled = true;
        private String osrmBaseUrl = "https://router.project-osrm.org";
        private int timeoutMs = 3000;
        private double recalcMinDistanceMeters = 500.0;
        private long recalcMinIntervalSeconds = 60;
        private double defaultSpeedKmh = 50.0;
    }

    @Getter
    @Setter
    public static class GeocodingProperties {
        private boolean enabled = true;
        private String nominatimBaseUrl = "https://nominatim.openstreetmap.org";
        private String userAgent = "TransitOPS/1.0";
        private int timeoutMs = 3000;
        private double reverseMinDistanceMeters = 1000.0;
        private long reverseMinIntervalSeconds = 120;
    }

    @Getter
    @Setter
    public static class HistoryProperties {
        private boolean enabled = true;
        private long minIntervalSeconds = 30;
        private double minDistanceMeters = 50.0;
    }

    @Getter
    @Setter
    public static class ProgressProperties {
        private double approachingThresholdKm = 10.0;
        private double arrivedThresholdKm = 0.5;
    }
}
