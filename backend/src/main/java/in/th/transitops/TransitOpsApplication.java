package in.th.transitops;

import in.th.transitops.config.TrackingProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableAsync
@EnableConfigurationProperties(TrackingProperties.class)
public class TransitOpsApplication {

    public static void main(String[] args) {
        SpringApplication.run(TransitOpsApplication.class, args);
    }

}
