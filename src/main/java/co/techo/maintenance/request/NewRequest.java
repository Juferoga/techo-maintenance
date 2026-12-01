package co.techo.maintenance.request;

import java.util.UUID;

public record NewRequest(
        UUID leaseId, String tenantUserId, Category category, Priority priority, String description) {
}
