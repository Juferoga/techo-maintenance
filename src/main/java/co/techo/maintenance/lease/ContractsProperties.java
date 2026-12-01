package co.techo.maintenance.lease;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.contracts")
public record ContractsProperties(
        URI url,
        Duration connectTimeout,
        Duration readTimeout,
        int maxAttempts,
        Duration initialBackoff,
        int windowSize,
        int minimumCalls,
        float failureRate,
        Duration openDuration) {
}
