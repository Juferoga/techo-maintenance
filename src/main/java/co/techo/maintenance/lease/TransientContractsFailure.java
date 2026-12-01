package co.techo.maintenance.lease;

class TransientContractsFailure extends RuntimeException {

    private static final long serialVersionUID = 1L;

    TransientContractsFailure(String message) {
        super(message);
    }

    TransientContractsFailure(Throwable cause) {
        super(cause);
    }
}
