package co.techo.maintenance.request;

final class CancelledState implements RequestState {

    @Override
    public RequestStatus status() {
        return RequestStatus.CANCELLED;
    }

    @Override
    public boolean acceptsAttachments() {
        return false;
    }
}
