package co.techo.maintenance.outbox;

import co.techo.commons.events.EventEnvelope;
import co.techo.commons.events.EventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.PublishRequest;

class SnsEventPublisher implements EventPublisher, AutoCloseable {

    private final SnsClient sns;
    private final String topicArn;
    private final ObjectMapper mapper;

    SnsEventPublisher(SnsClient sns, String topicArn, ObjectMapper mapper) {
        this.sns = sns;
        this.topicArn = topicArn;
        this.mapper = mapper;
    }

    @Override
    public void publish(EventEnvelope<?> event) {
        MessageAttributeValue type = MessageAttributeValue.builder()
                .dataType(EventMessage.ATTRIBUTE_DATA_TYPE)
                .stringValue(event.eventType())
                .build();
        sns.publish(PublishRequest.builder()
                .topicArn(topicArn)
                .message(EventMessage.body(event, mapper))
                .messageAttributes(Map.of(EventMessage.TYPE_ATTRIBUTE, type))
                .build());
    }

    @Override
    public void close() {
        sns.close();
    }
}
