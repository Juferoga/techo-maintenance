package co.techo.maintenance.request;

import co.techo.maintenance.web.Input;

public record AssignmentBody(String technicianUserId) {

    String technician() {
        Input input = new Input();
        String technician = input.userId("technicianUserId", technicianUserId);
        input.verify();
        return technician;
    }
}
