package co.techo.maintenance.attachment;

import co.techo.commons.error.NotFoundException;
import co.techo.commons.error.RuleViolationException;
import co.techo.maintenance.request.RequestRepository;
import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.shared.UnitOfWork;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AttachmentService {

    private final UnitOfWork unitOfWork;
    private final AttachmentRepository attachments;
    private final RequestRepository requests;
    private final FileStorage storage;
    private final Clock clock;

    public AttachmentService(
            UnitOfWork unitOfWork,
            AttachmentRepository attachments,
            RequestRepository requests,
            FileStorage storage,
            Clock clock) {
        this.unitOfWork = unitOfWork;
        this.attachments = attachments;
        this.requests = requests;
        this.storage = storage;
        this.clock = clock;
    }

    public PendingUpload requestUpload(NewAttachment command, Caller caller) {
        Attachment attachment = unitOfWork.execute(() -> {
            requireOpenRequest(command.requestId());
            Attachment pending = Attachment.pending(
                    command.requestId(), command.kind(), command.type(), caller.userId(), Instant.now(clock));
            attachments.add(pending);
            return pending;
        });
        SignedUrl signedUrl = storage.uploadUrl(
                attachment.objectKey(), attachment.contentType(), Audience.of(caller.context()));
        return new PendingUpload(attachment.id(), signedUrl);
    }

    public Attachment confirm(UUID attachmentId, UUID requestId, Caller caller) {
        Attachment found = unitOfWork.read(() -> {
            Attachment attachment = load(attachmentId, requestId, caller.userId());
            if (!attachment.isConfirmed()) {
                requireOpenRequest(attachment.requestId());
            }
            return attachment;
        });
        if (found.isConfirmed()) {
            return found;
        }
        if (!storage.exists(found.objectKey())) {
            throw new RuleViolationException(
                    "UPLOAD_NOT_FOUND", "Todavía no recibimos el archivo. Súbelo y vuelve a confirmar.");
        }
        return unitOfWork.execute(() -> {
            Attachment attachment = load(attachmentId, requestId, caller.userId());
            requireOpenRequest(attachment.requestId());
            attachment.confirm();
            return attachment;
        });
    }

    private Attachment load(UUID id, UUID requestId, String userId) {
        return attachments.findById(id)
                .filter(attachment -> attachment.wasCreatedBy(userId, requestId))
                .orElseThrow(() -> new NotFoundException("El adjunto no existe."));
    }

    private void requireOpenRequest(UUID requestId) {
        requests.findById(requestId)
                .orElseThrow(() -> new NotFoundException("La solicitud no existe."))
                .requireOpenForAttachments();
    }
}
