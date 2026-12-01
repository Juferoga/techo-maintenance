package co.techo.maintenance.request;

import co.techo.commons.error.ConflictException;
import java.time.Instant;

interface RequestState {

    String INVALID_TRANSITION = "INVALID_TRANSITION";

    RequestStatus status();

    default StatusChange assign(MaintenanceRequest request, String technician, String actor, Instant now) {
        throw rejected("asignar un técnico a");
    }

    default StatusChange start(MaintenanceRequest request, String actor, Instant now) {
        throw rejected("iniciar");
    }

    default StatusChange close(
            MaintenanceRequest request, String notes, boolean hasEvidence, String actor, Instant now) {
        throw rejected("cerrar");
    }

    default StatusChange cancel(MaintenanceRequest request, String actor, Instant now) {
        throw rejected("cancelar");
    }

    default boolean acceptsAttachments() {
        return true;
    }

    private ConflictException rejected(String action) {
        return new ConflictException(
                INVALID_TRANSITION,
                "No puedes " + action + " una solicitud que está " + status().label() + ".");
    }
}
