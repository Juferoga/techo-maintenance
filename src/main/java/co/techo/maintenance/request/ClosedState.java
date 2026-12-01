package co.techo.maintenance.request;

final class ClosedState implements RequestState {

    @Override
    public RequestStatus status() {
        return RequestStatus.CLOSED;
    }

    @Override
    public boolean acceptsAttachments() {
        return false;
    }
}
