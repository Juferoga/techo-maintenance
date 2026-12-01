package co.techo.maintenance.attachment;

import java.util.UUID;

public record NewAttachment(UUID requestId, AttachmentKind kind, ImageType type) {
}
