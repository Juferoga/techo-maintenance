package co.techo.maintenance.web;

import co.techo.commons.error.UnauthenticatedException;
import co.techo.commons.identity.UserIdentity;
import co.techo.commons.trace.RequestContext;
import co.techo.maintenance.shared.Caller;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

class CallerArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Caller.class
                || parameter.getParameterType() == RequestContext.class;
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory binderFactory) {
        RequestContext context = (RequestContext)
                request.getAttribute(CorrelationFilter.ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (parameter.getParameterType() == RequestContext.class) {
            return context;
        }
        UserIdentity user = UserIdentity.from(request::getHeader)
                .orElseThrow(() -> new UnauthenticatedException("Falta una identidad válida en la petición."));
        return new Caller(user, context);
    }
}
