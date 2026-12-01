package co.techo.maintenance.outbox;

import co.techo.commons.events.EventEnvelope;
import co.techo.maintenance.shared.TimeConfiguration;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    private static final int MAX_ERROR_LENGTH = 500;

    @Id
    private UUID eventId;
    private String eventType;
    private int version;
    private Instant occurredAt;
    private String requestId;
    private String traceparent;
    @JdbcTypeCode(SqlTypes.JSON)
    private String payload;
    private Instant publishedAt;
    private int attempts;
    private String lastError;

    protected OutboxEvent() {
    }

    static OutboxEvent pending(EventEnvelope<?> envelope, String payload) {
        OutboxEvent event = new OutboxEvent();
        event.eventId = envelope.eventId();
        event.eventType = envelope.eventType();
        event.version = envelope.version();
        event.occurredAt = envelope.occurredAt().toInstant();
        event.requestId = envelope.requestId();
        event.traceparent = envelope.traceparent();
        event.payload = payload;
        return event;
    }

    <T> EventEnvelope<T> envelope(String source, T data) {
        return new EventEnvelope<>(
                eventId,
                eventType,
                version,
                TimeConfiguration.local(occurredAt),
                requestId,
                traceparent,
                source,
                data);
    }

    void markPublished(Instant now) {
        attempts++;
        publishedAt = now;
        lastError = null;
    }

    void markFailed(RuntimeException failure) {
        attempts++;
        String description = failure.toString();
        lastError = description.substring(0, Math.min(description.length(), MAX_ERROR_LENGTH));
    }

    public UUID eventId() {
        return eventId;
    }

    public String eventType() {
        return eventType;
    }

    public String payload() {
        return payload;
    }

    public Instant publishedAt() {
        return publishedAt;
    }

    public int attempts() {
        return attempts;
    }

    public String lastError() {
        return lastError;
    }
}
