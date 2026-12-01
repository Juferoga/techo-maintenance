package co.techo.maintenance.outbox;

import java.util.Optional;

public interface OutboxRepository {

    void add(OutboxEvent event);

    Optional<OutboxEvent> lockNextPending();
}
