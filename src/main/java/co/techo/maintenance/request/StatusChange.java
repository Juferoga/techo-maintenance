package co.techo.maintenance.request;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "status_history")
public class StatusChange {

    @Id
    private UUID id;
    private UUID requestId;
    @Enumerated(EnumType.STRING)
    private RequestStatus fromStatus;
    @Enumerated(EnumType.STRING)
    private RequestStatus toStatus;
    private String changedBy;
    private String note;
    private Instant changedAt;

    protected StatusChange() {
    }

    static StatusChange of(UUID requestId, RequestStatus from, RequestStatus to, String actor, Instant now) {
        StatusChange change = new StatusChange();
        change.id = UUID.randomUUID();
        change.requestId = requestId;
        change.fromStatus = from;
        change.toStatus = to;
        change.changedBy = actor;
        change.changedAt = now;
        return change;
    }

    public RequestStatus fromStatus() {
        return fromStatus;
    }

    public RequestStatus toStatus() {
        return toStatus;
    }

    public String changedBy() {
        return changedBy;
    }

    public String note() {
        return note;
    }

    public Instant changedAt() {
        return changedAt;
    }
}
