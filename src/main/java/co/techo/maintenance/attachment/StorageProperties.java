package co.techo.maintenance.attachment;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.storage")
public record StorageProperties(
        String endpoint,
        String publicEndpoint,
        String bucket,
        String region,
        String accessKey,
        String secretKey,
        Duration uploadLifetime,
        Duration downloadLifetime) {
}
