package co.techo.maintenance.request;

import co.techo.commons.error.RuleViolationException;
import java.time.Instant;

final class InProgressState implements RequestState {

    private static final String EVIDENCE_REQUIRED = "EVIDENCE_REQUIRED";

    @Override
    public RequestStatus status() {
        return RequestStatus.IN_PROGRESS;
    }

    @Override
    public StatusChange close(
            MaintenanceRequest request, String notes, boolean hasEvidence, String actor, Instant now) {
        if (!hasEvidence) {
            throw new RuleViolationException(
                    EVIDENCE_REQUIRED, "Para cerrar la solicitud necesitas al menos una evidencia confirmada.");
        }
        request.recordClosure(notes, now);
        return request.moveTo(RequestStatus.CLOSED, actor, now);
    }
}
