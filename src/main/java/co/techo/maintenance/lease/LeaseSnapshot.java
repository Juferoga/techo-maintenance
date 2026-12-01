package co.techo.maintenance.lease;

import java.util.UUID;

public record LeaseSnapshot(UUID id, UUID unitId, String tenantUserId, String ownerUserId, String status) {

    private static final String ACTIVE = "ACTIVE";

    public boolean isActive() {
        return ACTIVE.equals(status);
    }

    boolean isComplete() {
        return id != null && unitId != null && tenantUserId != null && ownerUserId != null && status != null;
    }
}
