package co.techo.maintenance.attachment;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attachments")
public class Attachment {

    private static final String KEY_TEMPLATE = "maintenance/%s/%s.%s";

    @Id
    private UUID id;
    private UUID requestId;
    @Enumerated(EnumType.STRING)
    private AttachmentKind kind;
    @Enumerated(EnumType.STRING)
    private AttachmentStatus status;
    private String objectKey;
    private String contentType;
    private String uploadedBy;
    private Instant createdAt;

    protected Attachment() {
    }

    static Attachment pending(
            UUID requestId, AttachmentKind kind, ImageType type, String uploadedBy, Instant now) {
        Attachment attachment = new Attachment();
        attachment.id = UUID.randomUUID();
        attachment.requestId = requestId;
        attachment.kind = kind;
        attachment.status = AttachmentStatus.PENDING;
        attachment.objectKey = KEY_TEMPLATE.formatted(requestId, attachment.id, type.extension());
        attachment.contentType = type.contentType();
        attachment.uploadedBy = uploadedBy;
        attachment.createdAt = now;
        return attachment;
    }

    void confirm() {
        status = AttachmentStatus.CONFIRMED;
    }

    boolean wasCreatedBy(String userId, UUID request) {
        return uploadedBy.equals(userId) && requestId.equals(request);
    }

    boolean isConfirmed() {
        return status == AttachmentStatus.CONFIRMED;
    }

    public UUID id() {
        return id;
    }

    public UUID requestId() {
        return requestId;
    }

    public AttachmentKind kind() {
        return kind;
    }

    public String objectKey() {
        return objectKey;
    }

    public String contentType() {
        return contentType;
    }
}
