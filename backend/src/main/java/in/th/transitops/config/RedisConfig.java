package in.th.transitops.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class RedisConfig {

    private final TrackingProperties trackingProperties;

    @Bean
    public LettuceClientConfigurationBuilderCustomizer redisTlsCustomizer(
            @Value("${spring.data.redis.url:}") String redisUrl,
            @Value("${spring.data.redis.ssl.enabled:false}") boolean sslEnabled
    ) {
        return builder -> {
            String trimmedUrl = redisUrl == null ? "" : redisUrl.trim();
            boolean isRediss = trimmedUrl.regionMatches(true, 0, "rediss://", 0, "rediss://".length());
            boolean useTls = isRediss || sslEnabled;

            if (useTls) {
                var sslBuilder = builder.useSsl();
                if (!trackingProperties.getRedis().isSslVerifyPeer()) {
                    sslBuilder.disablePeerVerification();
                    log.warn("Redis TLS enabled with peer verification disabled (REDIS_SSL_VERIFY_PEER=false)");
                } else {
                    log.info("Redis TLS enabled with strict peer certificate verification");
                }
            }

            if (!trimmedUrl.isEmpty()) {
                try {
                    URI uri = URI.create(trimmedUrl);
                    log.info("Configured Redis endpoint: {}://{}:{}", uri.getScheme(), uri.getHost(), uri.getPort());
                } catch (IllegalArgumentException ex) {
                    log.error("Configured REDIS_URL is not a valid URI (check for unescaped special characters or quotes)");
                }
            }
        };
    }
}
