package co.techo.maintenance.request;

import co.techo.maintenance.web.Input;

public record CreateRequestBody(
        String leaseId, String tenantUserId, String category, String priority, String description) {

    private static final int MAX_DESCRIPTION = 2000;

    NewRequest toCommand() {
        Input input = new Input();
        NewRequest command = new NewRequest(
                input.uuid("leaseId", leaseId),
                input.userId("tenantUserId", tenantUserId),
                input.option("category", category, Category.class),
                input.option("priority", priority, Priority.class),
                input.text("description", description, MAX_DESCRIPTION));
        input.verify();
        return command;
    }
}
