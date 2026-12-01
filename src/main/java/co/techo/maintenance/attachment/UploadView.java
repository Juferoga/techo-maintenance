package co.techo.maintenance.attachment;

import java.time.OffsetDateTime;
import java.util.UUID;

public record UploadView(UUID attachmentId, String uploadUrl, OffsetDateTime expiresAt) {
}
