package co.techo.maintenance.request;

import java.util.List;
import java.util.UUID;

public interface StatusHistoryRepository {

    void add(StatusChange change);

    List<StatusChange> findByRequest(UUID requestId);
}
