package co.techo.maintenance.request;

public enum RequestStatus {

    OPEN("abierta"),
    ASSIGNED("asignada"),
    IN_PROGRESS("en curso"),
    CLOSED("cerrada"),
    CANCELLED("cancelada");

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    RequestState state() {
        return switch (this) {
            case OPEN -> new OpenState();
            case ASSIGNED -> new AssignedState();
            case IN_PROGRESS -> new InProgressState();
            case CLOSED -> new ClosedState();
            case CANCELLED -> new CancelledState();
        };
    }
}
