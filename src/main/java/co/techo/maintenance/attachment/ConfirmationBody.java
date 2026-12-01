package co.techo.maintenance.attachment;

import co.techo.maintenance.web.Input;
import java.util.UUID;

public record ConfirmationBody(String requestId) {

    UUID request() {
        Input input = new Input();
        UUID request = input.uuid("requestId", requestId);
        input.verify();
        return request;
    }
}
