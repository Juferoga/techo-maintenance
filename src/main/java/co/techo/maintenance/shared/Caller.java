package co.techo.maintenance.shared;

import co.techo.commons.identity.UserIdentity;
import co.techo.commons.trace.RequestContext;

public record Caller(UserIdentity user, RequestContext context) {

    public String userId() {
        return user.userId();
    }
}
