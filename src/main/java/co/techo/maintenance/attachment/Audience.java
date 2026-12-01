package co.techo.maintenance.attachment;

import co.techo.commons.http.ClientKind;
import co.techo.commons.trace.RequestContext;

public enum Audience {

    BROWSER,
    INTERNAL;

    public static Audience of(RequestContext context) {
        return context.client().filter(client -> client == ClientKind.BOT).isPresent() ? INTERNAL : BROWSER;
    }
}
