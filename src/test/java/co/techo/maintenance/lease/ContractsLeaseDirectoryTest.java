package co.techo.maintenance.lease;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.techo.commons.identity.UserIdentity;
import co.techo.commons.trace.RequestContext;
import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.shared.UpstreamException;
import co.techo.maintenance.support.StubServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ContractsLeaseDirectoryTest {

    private static final UUID LEASE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String TRACE_ID = "0af7651916cd43dd8448eb211c80319c";
    private static final String BODY = """
            {"id":"11111111-1111-1111-1111-111111111111",
             "unitId":"22222222-2222-2222-2222-222222222222","unitCode":"101",
             "tenantUserId":"inquilino.demo","ownerUserId":"propietario.demo",
             "status":"ACTIVE","guarantors":[]}
            """;

    private final Deque<StubServer.Reply> replies = new ArrayDeque<>();
    private final StubServer contracts = StubServer.start(request -> next());
    private CircuitBreaker circuitBreaker;

    @AfterEach
    void stop() {
        contracts.close();
    }

    @Test
    void readsTheLeaseForwardingWhoAsksAndTheTrace() {
        replies.add(StubServer.Reply.json(200, BODY));

        Optional<LeaseSnapshot> lease = directory(contracts.url()).find(LEASE, caller());

        assertThat(lease).hasValueSatisfying(found -> {
            assertThat(found.isActive()).isTrue();
            assertThat(found.ownerUserId()).isEqualTo("propietario.demo");
        });
        assertThat(contracts.received()).singleElement().satisfies(request -> {
            assertThat(request.path()).isEqualTo("/leases/" + LEASE);
            assertThat(request.headers().getFirst("X-Request-Id")).isEqualTo("peticion-de-ejemplo");
            assertThat(request.headers().getFirst("X-Client")).isEqualTo("web");
            assertThat(request.headers().getFirst("Remote-User")).isEqualTo("inquilino.demo");
            assertThat(request.headers().getFirst("Remote-Groups")).isEqualTo("inquilinos");
            assertThat(request.headers().getFirst("tracestate")).isEqualTo("demo=1");
            assertThat(request.headers().getFirst("traceparent"))
                    .startsWith("00-" + TRACE_ID + "-")
                    .doesNotContain("b7ad6b7169203331");
        });
    }

    @Test
    void retriesTransientFailuresUntilContractsAnswers() {
        replies.addAll(List.of(
                StubServer.Reply.json(503, ""),
                StubServer.Reply.json(429, ""),
                StubServer.Reply.json(200, BODY)));

        assertThat(directory(contracts.url()).find(LEASE, caller())).isPresent();
        assertThat(contracts.received()).hasSize(3);
    }

    @Test
    void doesNotRetryAMissingLease() {
        replies.add(StubServer.Reply.json(404, ""));

        assertThat(directory(contracts.url()).find(LEASE, caller())).isEmpty();
        assertThat(contracts.received()).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"400, '{}'", "200, '{\"status\":\"ACTIVE\"}'", "200, 'no es json'"})
    void reportsAnUnusableAnswerWithoutRetrying(int status, String body) {
        replies.add(StubServer.Reply.json(status, body));
        ContractsLeaseDirectory directory = directory(contracts.url());

        assertThatThrownBy(() -> directory.find(LEASE, caller()))
                .isInstanceOfSatisfying(UpstreamException.class,
                        failure -> assertThat(failure.status()).isEqualTo(502));
        assertThat(contracts.received()).hasSize(1);
    }

    @Test
    void opensTheCircuitAndStopsCallingAServiceThatKeepsFailing() {
        ContractsLeaseDirectory directory = directory(contracts.url());

        assertUnavailable(directory);
        assertUnavailable(directory);
        int callsWhenOpened = contracts.received().size();
        assertUnavailable(directory);

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(callsWhenOpened).isEqualTo(4);
        assertThat(contracts.received()).hasSize(callsWhenOpened);
    }

    @Test
    void giveUpWhenContractsTakesTooLong() {
        try (StubServer slow = StubServer.start(request -> {
            pause();
            return StubServer.Reply.json(200, BODY);
        })) {
            assertUnavailable(directory(slow.url()));
        }
    }

    @Test
    void treatsAnUnreachableServiceAsUnavailable() {
        URI closed = contracts.url();
        contracts.close();

        assertUnavailable(directory(closed));
    }

    private void assertUnavailable(ContractsLeaseDirectory directory) {
        assertThatThrownBy(() -> directory.find(LEASE, caller()))
                .isInstanceOfSatisfying(UpstreamException.class,
                        failure -> assertThat(failure.status()).isEqualTo(503));
    }

    private synchronized StubServer.Reply next() {
        return replies.isEmpty() ? StubServer.Reply.json(500, "") : replies.poll();
    }

    private ContractsLeaseDirectory directory(URI url) {
        ContractsProperties properties = new ContractsProperties(
                url,
                Duration.ofSeconds(1),
                Duration.ofMillis(300),
                3,
                Duration.ofMillis(1),
                4,
                4,
                50,
                Duration.ofMinutes(1));
        ContractsResilienceConfiguration resilience = new ContractsResilienceConfiguration();
        circuitBreaker = resilience.contractsCircuitBreaker(resilience.circuitBreakerRegistry(properties));
        return new ContractsLeaseDirectory(
                properties, circuitBreaker, resilience.contractsRetry(resilience.retryRegistry(properties)));
    }

    private static Caller caller() {
        Map<String, String> headers = Map.of(
                "X-Request-Id", "peticion-de-ejemplo",
                "X-Client", "web",
                "traceparent", "00-" + TRACE_ID + "-b7ad6b7169203331-01",
                "tracestate", "demo=1");
        return new Caller(
                new UserIdentity("inquilino.demo", "", "Inquilina de \u00c3\u0089jemplo \u00f1", Set.of("inquilinos")),
                RequestContext.from(headers::get));
    }

    private static void pause() {
        try {
            Thread.sleep(600);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
