package co.techo.maintenance.request;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class JpaStatusHistoryRepository implements StatusHistoryRepository {

    private final EntityManager entities;

    public JpaStatusHistoryRepository(EntityManager entities) {
        this.entities = entities;
    }

    @Override
    public void add(StatusChange change) {
        entities.persist(change);
    }

    @Override
    public List<StatusChange> findByRequest(UUID requestId) {
        return entities.createQuery(
                        "from StatusChange c where c.requestId = :requestId order by c.changedAt",
                        StatusChange.class)
                .setParameter("requestId", requestId)
                .getResultList();
    }
}
