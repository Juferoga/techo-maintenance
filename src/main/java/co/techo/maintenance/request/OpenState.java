package co.techo.maintenance.request;

import java.time.Instant;

final class OpenState implements RequestState {

    @Override
    public RequestStatus status() {
        return RequestStatus.OPEN;
    }

    @Override
    public StatusChange assign(MaintenanceRequest request, String technician, String actor, Instant now) {
        request.setTechnician(technician);
        return request.moveTo(RequestStatus.ASSIGNED, actor, now);
    }

    @Override
    public StatusChange cancel(MaintenanceRequest request, String actor, Instant now) {
        return request.moveTo(RequestStatus.CANCELLED, actor, now);
    }
}
