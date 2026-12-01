package co.techo.maintenance.web;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.trace.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {

    static final String ATTRIBUTE = RequestContext.class.getName();

    private static final String REQUEST_ID_KEY = "requestId";
    private static final String TRACE_ID_KEY = "traceId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RequestContext context = RequestContext.from(name -> header(request, name));
        request.setAttribute(ATTRIBUTE, context);
        response.setHeader(HeaderNames.REQUEST_ID, context.requestId());
        MDC.put(REQUEST_ID_KEY, context.requestId());
        MDC.put(TRACE_ID_KEY, context.traceparent().traceId());
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(REQUEST_ID_KEY);
            MDC.remove(TRACE_ID_KEY);
        }
    }

    private static String header(HttpServletRequest request, String name) {
        if (HeaderNames.TRACESTATE.equals(name)) {
            List<String> values = Collections.list(request.getHeaders(name));
            return values.isEmpty() ? null : String.join(",", values);
        }
        return request.getHeader(name);
    }
}
