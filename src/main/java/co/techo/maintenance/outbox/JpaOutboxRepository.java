package co.techo.maintenance.outbox;

import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOutboxRepository implements OutboxRepository {

    private static final String NEXT_PENDING = "select * from outbox_events where published_at is null "
            + "order by attempts, occurred_at limit 1 for update skip locked";

    private final EntityManager entities;

    public JpaOutboxRepository(EntityManager entities) {
        this.entities = entities;
    }

    @Override
    public void add(OutboxEvent event) {
        entities.persist(event);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<OutboxEvent> lockNextPending() {
        return entities.createNativeQuery(NEXT_PENDING, OutboxEvent.class)
                .getResultStream()
                .findFirst();
    }
}
