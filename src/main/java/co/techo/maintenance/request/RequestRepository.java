package co.techo.maintenance.request;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import java.util.Optional;
import java.util.UUID;

public interface RequestRepository {

    void add(MaintenanceRequest request);

    Optional<MaintenanceRequest> findById(UUID id);

    Page<MaintenanceRequest> search(RequestFilter filter, PageRequest page);
}
