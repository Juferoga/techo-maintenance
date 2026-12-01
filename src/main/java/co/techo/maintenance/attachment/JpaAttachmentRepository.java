package co.techo.maintenance.attachment;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class JpaAttachmentRepository implements AttachmentRepository {

    private final EntityManager entities;

    public JpaAttachmentRepository(EntityManager entities) {
        this.entities = entities;
    }

    @Override
    public void add(Attachment attachment) {
        entities.persist(attachment);
    }

    @Override
    public Optional<Attachment> findById(UUID id) {
        return Optional.ofNullable(entities.find(Attachment.class, id));
    }

    @Override
    public List<Attachment> findConfirmed(UUID requestId) {
        return entities.createQuery(
                        "from Attachment a where a.requestId = :requestId and a.status = :status "
                                + "order by a.createdAt, a.id",
                        Attachment.class)
                .setParameter("requestId", requestId)
                .setParameter("status", AttachmentStatus.CONFIRMED)
                .getResultList();
    }

    @Override
    public boolean hasConfirmed(UUID requestId, AttachmentKind kind) {
        return findConfirmed(requestId).stream().anyMatch(attachment -> attachment.kind() == kind);
    }
}
