package co.techo.maintenance.attachment;

import co.techo.maintenance.web.Input;

public record UploadBody(String requestId, String kind, String fileName, String contentType) {

    private static final int MAX_FILE_NAME = 255;

    NewAttachment toCommand() {
        Input input = new Input();
        var request = input.uuid("requestId", requestId);
        var attachmentKind = input.option("kind", kind, AttachmentKind.class);
        input.text("fileName", fileName, MAX_FILE_NAME);
        var type = ImageType.of(contentType).orElse(null);
        if (type == null) {
            input.reject("contentType", "Solo se aceptan image/jpeg, image/png e image/webp.");
        }
        input.verify();
        return new NewAttachment(request, attachmentKind, type);
    }
}
