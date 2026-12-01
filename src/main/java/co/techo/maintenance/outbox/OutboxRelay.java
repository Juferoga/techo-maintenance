package co.techo.maintenance.outbox;

import co.techo.commons.events.EventPublisher;
import co.techo.maintenance.shared.UnitOfWork;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class OutboxRelay {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);

    private enum Outcome {
        PUBLISHED,
        FAILED,
        IDLE
    }

    private final UnitOfWork unitOfWork;
    private final OutboxRepository events;
    private final EventPublisher publisher;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final int batchSize;
    private final Counter published;
    private final Counter failed;

    public OutboxRelay(
            UnitOfWork unitOfWork,
            OutboxRepository events,
            EventPublisher publisher,
            ObjectMapper mapper,
            Clock clock,
            EventProperties properties,
            MeterRegistry meters) {
        this.unitOfWork = unitOfWork;
        this.events = events;
        this.publisher = publisher;
        this.mapper = mapper;
        this.clock = clock;
        this.batchSize = properties.relayBatchSize();
        this.published = meters.counter("outbox.published");
        this.failed = meters.counter("outbox.failed");
    }

    public void publishPending() {
        for (int sent = 0; sent < batchSize; sent++) {
            if (unitOfWork.execute(this::publishNext) != Outcome.PUBLISHED) {
                return;
            }
        }
    }

    private Outcome publishNext() {
        return events.lockNextPending().map(this::deliver).orElse(Outcome.IDLE);
    }

    private Outcome deliver(OutboxEvent event) {
        try {
            publisher.publish(event.envelope(Outbox.SOURCE, data(event)));
            event.markPublished(Instant.now(clock));
            published.increment();
            return Outcome.PUBLISHED;
        } catch (RuntimeException failure) {
            LOG.warn("No se pudo publicar el evento {}", event.eventId(), failure);
            event.markFailed(failure);
            failed.increment();
            return Outcome.FAILED;
        }
    }

    private JsonNode data(OutboxEvent event) {
        try {
            return mapper.readTree(event.payload());
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("El payload guardado no es JSON", failure);
        }
    }
}
