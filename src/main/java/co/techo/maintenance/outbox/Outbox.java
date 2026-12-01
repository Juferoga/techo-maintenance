package co.techo.maintenance.outbox;

import co.techo.commons.events.EventEnvelope;
import co.techo.commons.trace.RequestContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class Outbox {

    static final String SOURCE = "maintenance";

    private final OutboxRepository events;
    private final ObjectMapper mapper;
    private final Clock clock;

    public Outbox(OutboxRepository events, ObjectMapper mapper, Clock clock) {
        this.events = events;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String eventType, Object data, RequestContext context) {
        EventEnvelope<Object> envelope = EventEnvelope.create(eventType, SOURCE, data, context, clock);
        try {
            events.add(OutboxEvent.pending(envelope, mapper.writeValueAsString(data)));
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("No se pudo serializar el evento " + eventType, failure);
        }
    }
}
