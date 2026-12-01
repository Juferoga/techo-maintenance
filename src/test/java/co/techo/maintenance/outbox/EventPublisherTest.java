package co.techo.maintenance.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import co.techo.commons.events.EventEnvelope;
import co.techo.commons.events.EventPublisher;
import co.techo.maintenance.support.StubServer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;

class EventPublisherTest {

    private static final String ROUTES = "eventos/rutas.json";

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @BeforeAll
    static void toyCredentials() {
        System.setProperty("aws.accessKeyId", "local");
        System.setProperty("aws.secretAccessKey", "local");
    }

    @AfterAll
    static void forgetCredentials() {
        System.clearProperty("aws.accessKeyId");
        System.clearProperty("aws.secretAccessKey");
    }

    @Test
    void sendsTheEnvelopeToTheQueueOfTheRoutingTable() throws IOException {
        try (StubServer queue = StubServer.start(request -> accepted(request.body()))) {
            String queueUrl = queue.url() + "/000000000000/techo-notification-events";
            EventPublisher publisher = new PublisherConfiguration()
                    .eventPublisher(properties("sqs-routes", ROUTES, queue.url().toString(), queueUrl), mapper);

            publisher.publish(event("maintenance.assigned"));

            assertThat(queue.received()).hasSize(1);
            JsonNode sent = mapper.readTree(queue.received().getFirst().body());
            assertThat(sent.get("QueueUrl").asText()).isEqualTo(queueUrl);
            assertThat(sent.at("/MessageAttributes/eventType/StringValue").asText())
                    .isEqualTo("maintenance.assigned");
            JsonNode envelope = mapper.readTree(sent.get("MessageBody").asText());
            assertThat(envelope.properties()).extracting(Map.Entry::getKey).containsExactlyInAnyOrder(
                    "eventId", "eventType", "version", "occurredAt", "requestId", "traceparent", "source", "data");
            assertThat(envelope.get("occurredAt").asText()).isEqualTo("2026-12-01T10:00:00-05:00");
            assertThatThrownBy(() -> publisher.publish(event("lease.unknown")))
                    .hasMessageContaining("No hay ruta");
        }
    }

    @Test
    void publishesTheEnvelopeToTheTopicWithItsTypeAsAttribute() throws IOException {
        SnsClient sns = mock(SnsClient.class);
        ArgumentCaptor<PublishRequest> published = ArgumentCaptor.forClass(PublishRequest.class);

        new SnsEventPublisher(sns, "arn:aws:sns:us-east-1:000000000000:techo-domain-events", mapper)
                .publish(event("maintenance.closed"));

        verify(sns).publish(published.capture());
        assertThat(published.getValue().topicArn()).endsWith(":techo-domain-events");
        assertThat(published.getValue().messageAttributes().get("eventType").stringValue())
                .isEqualTo("maintenance.closed");
        assertThat(mapper.readTree(published.getValue().message()).get("source").asText())
                .isEqualTo("maintenance");
    }

    @ParameterizedTest
    @CsvSource({
        "sqs-routes, '', http://queue.test/0/techo-notification-events, EVENT_ROUTES_FILE",
        "sqs-routes, eventos/rutas.json, '', techo-notification-events",
        "sns, '', '', SNS_TOPIC_ARN",
        "kafka, '', '', EVENT_PUBLISHER"
    })
    void refusesToStartWithAnIncompleteConfiguration(
            String kind, String routesFile, String queueUrl, String missing) {
        EventProperties properties = properties(kind, routesFile, "", queueUrl);

        assertThatThrownBy(() -> new PublisherConfiguration().eventPublisher(properties, mapper))
                .hasMessageContaining(missing);
    }

    private static EventProperties properties(String kind, String routesFile, String endpoint, String queueUrl) {
        return new EventProperties(
                kind, routesFile, "us-east-1", endpoint, "", List.of(queueUrl), false, Duration.ofSeconds(2), 20);
    }

    private static EventEnvelope<Map<String, String>> event(String type) {
        return new EventEnvelope<>(
                UUID.randomUUID(),
                type,
                1,
                OffsetDateTime.parse("2026-12-01T10:00:00-05:00"),
                "peticion-de-ejemplo",
                "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-00",
                "maintenance",
                Map.of("status", "ASSIGNED"));
    }

    private StubServer.Reply accepted(String request) {
        try {
            JsonNode sent = mapper.readTree(request);
            String bodyChecksum = md5(sent.get("MessageBody").asText().getBytes(StandardCharsets.UTF_8));
            String attributeChecksum = md5(encodedTypeAttribute(
                    sent.at("/MessageAttributes/eventType/StringValue").asText()));
            return new StubServer.Reply(
                    200,
                    """
                    {"MessageId":"mensaje-de-ejemplo","MD5OfMessageBody":"%s","MD5OfMessageAttributes":"%s"}
                    """.formatted(bodyChecksum, attributeChecksum),
                    "application/x-amz-json-1.0");
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static byte[] encodedTypeAttribute(String value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            writeSized(output, "eventType");
            writeSized(output, "String");
            output.writeByte(1);
            writeSized(output, value);
        }
        return bytes.toByteArray();
    }

    private static void writeSized(DataOutputStream output, String text) throws IOException {
        byte[] encoded = text.getBytes(StandardCharsets.UTF_8);
        output.writeInt(encoded.length);
        output.write(encoded);
    }

    private static String md5(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(content));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
