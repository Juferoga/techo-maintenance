package co.techo.maintenance.request;

import co.techo.maintenance.shared.TimeConfiguration;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RequestView(
        UUID id,
        UUID unitId,
        UUID leaseId,
        String tenantUserId,
        String ownerUserId,
        String technicianUserId,
        Category category,
        Priority priority,
        String description,
        RequestStatus status,
        String channel,
        OffsetDateTime createdAt,
        OffsetDateTime closedAt) {

    static RequestView of(MaintenanceRequest request) {
        return new RequestView(
                request.id(),
                request.unitId(),
                request.leaseId(),
                request.tenantUserId(),
                request.ownerUserId(),
                request.technicianUserId(),
                request.category(),
                request.priority(),
                request.description(),
                request.status(),
                request.channel().value(),
                TimeConfiguration.local(request.createdAt()),
                TimeConfiguration.local(request.closedAt()));
    }
}
