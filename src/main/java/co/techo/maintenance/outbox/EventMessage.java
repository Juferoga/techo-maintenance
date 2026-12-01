package co.techo.maintenance.outbox;

import co.techo.commons.events.EventEnvelope;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

final class EventMessage {

    static final String TYPE_ATTRIBUTE = "eventType";
    static final String ATTRIBUTE_DATA_TYPE = "String";

    private EventMessage() {
    }

    static String body(EventEnvelope<?> event, ObjectMapper mapper) {
        try {
            return mapper.writeValueAsString(event);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("No se pudo serializar el evento " + event.eventId(), failure);
        }
    }
}
