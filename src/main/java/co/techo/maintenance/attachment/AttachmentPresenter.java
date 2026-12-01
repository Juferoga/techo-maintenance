package co.techo.maintenance.attachment;

import co.techo.commons.trace.RequestContext;
import org.springframework.stereotype.Component;

@Component
public class AttachmentPresenter {

    private final FileStorage storage;

    public AttachmentPresenter(FileStorage storage) {
        this.storage = storage;
    }

    public AttachmentView present(Attachment attachment, RequestContext context) {
        SignedUrl download = storage.downloadUrl(attachment.objectKey(), Audience.of(context));
        return new AttachmentView(attachment.id(), attachment.kind(), attachment.contentType(), download.url());
    }
}
