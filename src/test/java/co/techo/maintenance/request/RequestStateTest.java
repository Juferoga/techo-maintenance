package co.techo.maintenance.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.techo.commons.error.ConflictException;
import co.techo.commons.http.ClientKind;
import co.techo.maintenance.lease.LeaseSnapshot;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class RequestStateTest {

    private static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");

    private enum Action {
        ASSIGN(request -> request.assign("tecnico.demo", "admin.demo", NOW)),
        START(request -> request.start("tecnico.demo", NOW)),
        CLOSE(request -> request.close("Listo", true, "tecnico.demo", NOW)),
        CANCEL(request -> request.cancel("inquilino.demo", NOW));

        private final Function<MaintenanceRequest, StatusChange> apply;

        Action(Function<MaintenanceRequest, StatusChange> apply) {
            this.apply = apply;
        }
    }

    private static final Map<RequestStatus, Map<Action, RequestStatus>> ALLOWED = Map.of(
            RequestStatus.OPEN, Map.of(
                    Action.ASSIGN, RequestStatus.ASSIGNED,
                    Action.CANCEL, RequestStatus.CANCELLED),
            RequestStatus.ASSIGNED, Map.of(
                    Action.ASSIGN, RequestStatus.ASSIGNED,
                    Action.START, RequestStatus.IN_PROGRESS,
                    Action.CANCEL, RequestStatus.CANCELLED),
            RequestStatus.IN_PROGRESS, Map.of(Action.CLOSE, RequestStatus.CLOSED),
            RequestStatus.CLOSED, Map.of(),
            RequestStatus.CANCELLED, Map.of());

    static Stream<Arguments> everyTransition() {
        return Arrays.stream(RequestStatus.values())
                .flatMap(from -> Arrays.stream(Action.values()).map(action -> Arguments.of(from, action)));
    }

    @ParameterizedTest
    @MethodSource("everyTransition")
    void onlyFollowsTheTransitionsOfTheLifecycle(RequestStatus from, Action action) {
        MaintenanceRequest request = requestIn(from);
        RequestStatus expected = ALLOWED.get(from).get(action);

        if (expected == null) {
            assertThatThrownBy(() -> action.apply.apply(request)).isInstanceOf(ConflictException.class);
            assertThat(request.status()).isEqualTo(from);
        } else {
            StatusChange change = action.apply.apply(request);
            assertThat(request.status()).isEqualTo(expected);
            assertThat(change.fromStatus()).isEqualTo(from);
            assertThat(change.toStatus()).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @EnumSource(value = RequestStatus.class, names = {"CLOSED", "CANCELLED"})
    void refusesPhotosOnceTheRequestIsOver(RequestStatus over) {
        assertThatThrownBy(requestIn(over)::requireOpenForAttachments).isInstanceOf(ConflictException.class);
    }

    private static MaintenanceRequest requestIn(RequestStatus status) {
        LeaseSnapshot lease = new LeaseSnapshot(
                UUID.randomUUID(), UUID.randomUUID(), "inquilino.demo", "propietario.demo", "ACTIVE");
        MaintenanceRequest request = MaintenanceRequest.open(
                lease, Category.OTHER, Priority.LOW, "Ejemplo", ClientKind.WEB, NOW);
        request.moveTo(status, "admin.demo", NOW);
        return request;
    }
}
