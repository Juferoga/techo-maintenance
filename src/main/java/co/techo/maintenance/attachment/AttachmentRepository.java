package co.techo.maintenance.attachment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository {

    void add(Attachment attachment);

    Optional<Attachment> findById(UUID id);

    List<Attachment> findConfirmed(UUID requestId);

    boolean hasConfirmed(UUID requestId, AttachmentKind kind);
}
