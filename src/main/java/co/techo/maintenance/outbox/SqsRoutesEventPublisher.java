package co.techo.maintenance.outbox;

import co.techo.commons.events.EventEnvelope;
import co.techo.commons.events.EventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;

class SqsRoutesEventPublisher implements EventPublisher, AutoCloseable {

    private final SqsClient sqs;
    private final EventRoutes routes;
    private final ObjectMapper mapper;

    SqsRoutesEventPublisher(SqsClient sqs, EventRoutes routes, ObjectMapper mapper) {
        this.sqs = sqs;
        this.routes = routes;
        this.mapper = mapper;
    }

    @Override
    public void publish(EventEnvelope<?> event) {
        String body = EventMessage.body(event, mapper);
        MessageAttributeValue type = MessageAttributeValue.builder()
                .dataType(EventMessage.ATTRIBUTE_DATA_TYPE)
                .stringValue(event.eventType())
                .build();
        for (String queueUrl : routes.queueUrlsFor(event.eventType())) {
            sqs.sendMessage(send -> send
                    .queueUrl(queueUrl)
                    .messageBody(body)
                    .messageAttributes(Map.of(EventMessage.TYPE_ATTRIBUTE, type)));
        }
    }

    @Override
    public void close() {
        sqs.close();
    }
}
