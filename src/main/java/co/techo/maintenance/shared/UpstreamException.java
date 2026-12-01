package co.techo.maintenance.shared;

public class UpstreamException extends RuntimeException {

    public static final int BAD_GATEWAY = 502;
    public static final int UNAVAILABLE = 503;
    public static final String CODE = "UPSTREAM_ERROR";

    private static final long serialVersionUID = 1L;

    private final int status;

    private UpstreamException(int status, String detail, Throwable cause) {
        super(detail, cause);
        this.status = status;
    }

    public static UpstreamException invalidResponse(String detail, Throwable cause) {
        return new UpstreamException(BAD_GATEWAY, detail, cause);
    }

    public static UpstreamException unavailable(String detail, Throwable cause) {
        return new UpstreamException(UNAVAILABLE, detail, cause);
    }

    public int status() {
        return status;
    }
}
