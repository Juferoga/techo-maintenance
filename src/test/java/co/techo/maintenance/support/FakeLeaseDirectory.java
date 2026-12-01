package co.techo.maintenance.support;

import co.techo.maintenance.lease.LeaseDirectory;
import co.techo.maintenance.lease.LeaseSnapshot;
import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.shared.UpstreamException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeLeaseDirectory implements LeaseDirectory {

    private final Map<UUID, LeaseSnapshot> leases = new HashMap<>();
    private boolean down;

    public LeaseSnapshot register(String tenant, String owner, String status) {
        LeaseSnapshot lease = new LeaseSnapshot(UUID.randomUUID(), UUID.randomUUID(), tenant, owner, status);
        leases.put(lease.id(), lease);
        return lease;
    }

    public void goDown() {
        down = true;
    }

    public void reset() {
        down = false;
        leases.clear();
    }

    @Override
    public Optional<LeaseSnapshot> find(UUID leaseId, Caller caller) {
        if (down) {
            throw UpstreamException.unavailable("No pudimos consultar el contrato.", null);
        }
        return Optional.ofNullable(leases.get(leaseId));
    }
}
