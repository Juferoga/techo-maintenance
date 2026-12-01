package co.techo.maintenance.attachment;

import java.util.UUID;

public record AttachmentView(UUID id, AttachmentKind kind, String contentType, String url) {
}
