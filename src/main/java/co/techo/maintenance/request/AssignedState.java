package co.techo.maintenance.request;

import java.time.Instant;

final class AssignedState implements RequestState {

    @Override
    public RequestStatus status() {
        return RequestStatus.ASSIGNED;
    }

    @Override
    public StatusChange assign(MaintenanceRequest request, String technician, String actor, Instant now) {
        request.setTechnician(technician);
        return request.moveTo(RequestStatus.ASSIGNED, actor, now);
    }

    @Override
    public StatusChange start(MaintenanceRequest request, String actor, Instant now) {
        return request.moveTo(RequestStatus.IN_PROGRESS, actor, now);
    }

    @Override
    public StatusChange cancel(MaintenanceRequest request, String actor, Instant now) {
        return request.moveTo(RequestStatus.CANCELLED, actor, now);
    }
}
