package co.techo.maintenance.request;

import co.techo.commons.error.ConflictException;
import co.techo.commons.http.ClientKind;
import co.techo.maintenance.lease.LeaseSnapshot;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "requests")
public class MaintenanceRequest {

    @Id
    private UUID id;
    private UUID unitId;
    private UUID leaseId;
    private String tenantUserId;
    private String ownerUserId;
    private String technicianUserId;
    @Enumerated(EnumType.STRING)
    private Category category;
    @Enumerated(EnumType.STRING)
    private Priority priority;
    private String description;
    @Enumerated(EnumType.STRING)
    private RequestStatus status;
    @Convert(converter = ChannelConverter.class)
    private ClientKind channel;
    private String closingNotes;
    private Instant closedAt;
    @Version
    private Long version;
    private Instant createdAt;
    private Instant updatedAt;

    protected MaintenanceRequest() {
    }

    public static MaintenanceRequest open(
            LeaseSnapshot lease,
            Category category,
            Priority priority,
            String description,
            ClientKind channel,
            Instant now) {
        MaintenanceRequest request = new MaintenanceRequest();
        request.id = UUID.randomUUID();
        request.unitId = lease.unitId();
        request.leaseId = lease.id();
        request.tenantUserId = lease.tenantUserId();
        request.ownerUserId = lease.ownerUserId();
        request.category = category;
        request.priority = priority;
        request.description = description;
        request.status = RequestStatus.OPEN;
        request.channel = channel;
        request.createdAt = now;
        request.updatedAt = now;
        return request;
    }

    public StatusChange opening(String actor) {
        return StatusChange.of(id, null, status, actor, createdAt);
    }

    public StatusChange assign(String technician, String actor, Instant now) {
        return status.state().assign(this, technician, actor, now);
    }

    public StatusChange start(String actor, Instant now) {
        return status.state().start(this, actor, now);
    }

    public StatusChange close(String notes, boolean hasEvidence, String actor, Instant now) {
        return status.state().close(this, notes, hasEvidence, actor, now);
    }

    public StatusChange cancel(String actor, Instant now) {
        return status.state().cancel(this, actor, now);
    }

    public void requireOpenForAttachments() {
        if (!status.state().acceptsAttachments()) {
            throw new ConflictException(
                    "No puedes agregar fotos a una solicitud que está " + status.label() + ".");
        }
    }

    void setTechnician(String technician) {
        this.technicianUserId = technician;
    }

    void recordClosure(String notes, Instant now) {
        this.closingNotes = notes;
        this.closedAt = now;
    }

    StatusChange moveTo(RequestStatus next, String actor, Instant now) {
        StatusChange change = StatusChange.of(id, status, next, actor, now);
        this.status = next;
        this.updatedAt = now;
        return change;
    }

    public UUID id() {
        return id;
    }

    public UUID unitId() {
        return unitId;
    }

    public UUID leaseId() {
        return leaseId;
    }

    public String tenantUserId() {
        return tenantUserId;
    }

    public String ownerUserId() {
        return ownerUserId;
    }

    public String technicianUserId() {
        return technicianUserId;
    }

    public Category category() {
        return category;
    }

    public Priority priority() {
        return priority;
    }

    public String description() {
        return description;
    }

    public RequestStatus status() {
        return status;
    }

    public ClientKind channel() {
        return channel;
    }

    public String closingNotes() {
        return closingNotes;
    }

    public Instant closedAt() {
        return closedAt;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
