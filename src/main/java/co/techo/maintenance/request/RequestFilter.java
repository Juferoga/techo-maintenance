package co.techo.maintenance.request;

import java.util.UUID;

public record RequestFilter(
        String tenantUserId, String ownerUserId, String technicianUserId, UUID unitId, RequestStatus status) {
}
