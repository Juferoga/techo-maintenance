package co.techo.maintenance.request;

import java.util.UUID;

public record MaintenanceEvent(
        UUID maintenanceRequestId,
        UUID unitId,
        String tenantUserId,
        String ownerUserId,
        String technicianUserId,
        Category category,
        RequestStatus status) {

    public static final String CREATED = "maintenance.created";
    public static final String ASSIGNED = "maintenance.assigned";
    public static final String CLOSED = "maintenance.closed";

    static MaintenanceEvent of(MaintenanceRequest request) {
        return new MaintenanceEvent(
                request.id(),
                request.unitId(),
                request.tenantUserId(),
                request.ownerUserId(),
                request.technicianUserId(),
                request.category(),
                request.status());
    }
}
