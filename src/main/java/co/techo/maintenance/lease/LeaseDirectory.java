package co.techo.maintenance.lease;

import co.techo.maintenance.shared.Caller;
import java.util.Optional;
import java.util.UUID;

public interface LeaseDirectory {

    Optional<LeaseSnapshot> find(UUID leaseId, Caller caller);
}
