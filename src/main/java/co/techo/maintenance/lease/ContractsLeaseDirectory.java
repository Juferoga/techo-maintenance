package co.techo.maintenance.lease;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.trace.RequestContext;
import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.shared.UpstreamException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class ContractsLeaseDirectory implements LeaseDirectory {

    private static final String UNAVAILABLE = "No pudimos consultar el contrato. Intenta de nuevo en un momento.";
    private static final String INVALID = "La respuesta del servicio de contratos no es válida.";

    private final RestClient client;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public ContractsLeaseDirectory(ContractsProperties properties, CircuitBreaker circuitBreaker, Retry retry) {
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build());
        requests.setReadTimeout(properties.readTimeout());
        this.client = RestClient.builder()
                .requestFactory(requests)
                .baseUrl(properties.url().toString())
                .build();
        this.circuitBreaker = circuitBreaker;
        this.retry = retry;
    }

    @Override
    public Optional<LeaseSnapshot> find(UUID leaseId, Caller caller) {
        Supplier<Optional<LeaseSnapshot>> guarded =
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> request(leaseId, caller));
        try {
            return Retry.decorateSupplier(retry, guarded).get();
        } catch (CallNotPermittedException | TransientContractsFailure failure) {
            throw UpstreamException.unavailable(UNAVAILABLE, failure);
        }
    }

    private Optional<LeaseSnapshot> request(UUID leaseId, Caller caller) {
        try {
            return client.get()
                    .uri("/leases/{id}", leaseId)
                    .headers(headers -> propagate(headers, caller))
                    .exchange((sent, response) -> {
                        HttpStatusCode status = response.getStatusCode();
                        if (status.isSameCodeAs(HttpStatus.NOT_FOUND)) {
                            return Optional.<LeaseSnapshot>empty();
                        }
                        if (status.is5xxServerError() || status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
                            throw new TransientContractsFailure("contracts respondió " + status.value());
                        }
                        if (!status.is2xxSuccessful()) {
                            throw UpstreamException.invalidResponse(INVALID, null);
                        }
                        return Optional.of(complete(response.bodyTo(LeaseSnapshot.class)));
                    });
        } catch (ResourceAccessException failure) {
            throw new TransientContractsFailure(failure);
        } catch (RestClientException failure) {
            if (failure.getCause() instanceof IOException) {
                throw new TransientContractsFailure(failure);
            }
            throw UpstreamException.invalidResponse(INVALID, failure);
        }
    }

    private static LeaseSnapshot complete(LeaseSnapshot lease) {
        if (lease == null || !lease.isComplete()) {
            throw UpstreamException.invalidResponse(INVALID, null);
        }
        return lease;
    }

    private static void propagate(HttpHeaders headers, Caller caller) {
        RequestContext context = caller.context();
        headers.set(HeaderNames.REQUEST_ID, context.requestId());
        headers.set(HeaderNames.TRACEPARENT, context.traceparent().child().value());
        context.tracestate().ifPresent(value -> headers.set(HeaderNames.TRACESTATE, value));
        context.client().ifPresent(client -> headers.set(HeaderNames.CLIENT, client.value()));
        headers.set(HeaderNames.REMOTE_USER, caller.userId());
        setIfPresent(headers, HeaderNames.REMOTE_EMAIL, caller.user().email());
        setIfPresent(headers, HeaderNames.REMOTE_NAME, caller.user().name());
        setIfPresent(headers, HeaderNames.REMOTE_GROUPS, String.join(",", caller.user().groups()));
    }

    private static void setIfPresent(HttpHeaders headers, String name, String value) {
        if (!value.isEmpty()) {
            headers.set(name, value);
        }
    }
}
