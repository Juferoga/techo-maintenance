package co.techo.maintenance.attachment;

import java.util.UUID;

public record PendingUpload(UUID attachmentId, SignedUrl signedUrl) {
}
