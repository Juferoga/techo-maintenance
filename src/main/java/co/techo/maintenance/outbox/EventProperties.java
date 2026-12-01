package co.techo.maintenance.outbox;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.events")
public record EventProperties(
        String publisher,
        String routesFile,
        String region,
        String sqsEndpoint,
        String topicArn,
        List<String> queueUrls,
        boolean relayEnabled,
        Duration relayDelay,
        int relayBatchSize) {
}
