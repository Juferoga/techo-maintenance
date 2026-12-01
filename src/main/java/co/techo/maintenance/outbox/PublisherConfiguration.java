package co.techo.maintenance.outbox;

import co.techo.commons.events.EventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

@Configuration
public class PublisherConfiguration {

    private static final String SQS_ROUTES = "sqs-routes";
    private static final String SNS = "sns";
    private static final Duration CALL_TIMEOUT = Duration.ofSeconds(5);
    private static final List<String> OWN_EVENT_TYPES =
            List.of("maintenance.created", "maintenance.assigned", "maintenance.closed");

    @Bean
    EventPublisher eventPublisher(EventProperties properties, ObjectMapper mapper) {
        return switch (properties.publisher()) {
            case SQS_ROUTES -> sqsRoutes(properties, mapper);
            case SNS -> sns(properties, mapper);
            default -> throw new IllegalStateException("EVENT_PUBLISHER debe ser sqs-routes o sns");
        };
    }

    private static EventPublisher sqsRoutes(EventProperties properties, ObjectMapper mapper) {
        require(properties.routesFile(), "EVENT_ROUTES_FILE");
        EventRoutes routes = EventRoutes.load(Path.of(properties.routesFile()), properties.queueUrls(), mapper);
        OWN_EVENT_TYPES.forEach(routes::queueUrlsFor);
        SqsClientBuilder client = SqsClient.builder()
                .region(Region.of(properties.region()))
                .overrideConfiguration(override -> override.apiCallTimeout(CALL_TIMEOUT));
        if (!properties.sqsEndpoint().isBlank()) {
            client.endpointOverride(URI.create(properties.sqsEndpoint()));
        }
        return new SqsRoutesEventPublisher(client.build(), routes, mapper);
    }

    private static EventPublisher sns(EventProperties properties, ObjectMapper mapper) {
        require(properties.topicArn(), "SNS_TOPIC_ARN");
        SnsClient client = SnsClient.builder()
                .region(Region.of(properties.region()))
                .overrideConfiguration(override -> override.apiCallTimeout(CALL_TIMEOUT))
                .build();
        return new SnsEventPublisher(client, properties.topicArn(), mapper);
    }

    private static void require(String value, String variable) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta la variable " + variable);
        }
    }
}
