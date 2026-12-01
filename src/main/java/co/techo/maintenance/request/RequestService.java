package co.techo.maintenance.request;

import co.techo.commons.error.FieldError;
import co.techo.commons.error.NotFoundException;
import co.techo.commons.error.RuleViolationException;
import co.techo.commons.error.ValidationException;
import co.techo.commons.http.ClientKind;
import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.maintenance.attachment.AttachmentKind;
import co.techo.maintenance.attachment.AttachmentRepository;
import co.techo.maintenance.lease.LeaseDirectory;
import co.techo.maintenance.lease.LeaseSnapshot;
import co.techo.maintenance.outbox.Outbox;
import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.shared.UnitOfWork;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;

@Service
public class RequestService {

    private final UnitOfWork unitOfWork;
    private final RequestRepository requests;
    private final StatusHistoryRepository history;
    private final AttachmentRepository attachments;
    private final LeaseDirectory leases;
    private final Outbox outbox;
    private final Clock clock;

    public RequestService(
            UnitOfWork unitOfWork,
            RequestRepository requests,
            StatusHistoryRepository history,
            AttachmentRepository attachments,
            LeaseDirectory leases,
            Outbox outbox,
            Clock clock) {
        this.unitOfWork = unitOfWork;
        this.requests = requests;
        this.history = history;
        this.attachments = attachments;
        this.leases = leases;
        this.outbox = outbox;
        this.clock = clock;
    }

    public RequestRecord create(NewRequest command, Caller caller) {
        ClientKind channel = channelOf(caller);
        LeaseSnapshot lease = activeLeaseOfTenant(command, caller);
        return unitOfWork.execute(() -> {
            MaintenanceRequest request = MaintenanceRequest.open(
                    lease,
                    command.category(),
                    command.priority(),
                    command.description(),
                    channel,
                    Instant.now(clock));
            requests.add(request);
            history.add(request.opening(caller.userId()));
            announce(MaintenanceEvent.CREATED, request, caller);
            return recordOf(request);
        });
    }

    public RequestRecord find(UUID id) {
        return unitOfWork.read(() -> recordOf(load(id)));
    }

    public Page<MaintenanceRequest> search(RequestFilter filter, PageRequest page) {
        return unitOfWork.read(() -> requests.search(filter, page));
    }

    public RequestRecord assign(UUID id, String technician, Caller caller) {
        return transition(id, request -> {
            StatusChange change = request.assign(technician, caller.userId(), Instant.now(clock));
            announce(MaintenanceEvent.ASSIGNED, request, caller);
            return change;
        });
    }

    public RequestRecord start(UUID id, Caller caller) {
        return transition(id, request -> request.start(caller.userId(), Instant.now(clock)));
    }

    public RequestRecord close(UUID id, String notes, Caller caller) {
        return transition(id, request -> {
            boolean hasEvidence = attachments.hasConfirmed(id, AttachmentKind.EVIDENCE);
            StatusChange change = request.close(notes, hasEvidence, caller.userId(), Instant.now(clock));
            announce(MaintenanceEvent.CLOSED, request, caller);
            return change;
        });
    }

    public void cancel(UUID id, Caller caller) {
        transition(id, request -> request.cancel(caller.userId(), Instant.now(clock)));
    }

    private RequestRecord transition(UUID id, Function<MaintenanceRequest, StatusChange> action) {
        return unitOfWork.execute(() -> {
            MaintenanceRequest request = load(id);
            history.add(action.apply(request));
            return recordOf(request);
        });
    }

    private MaintenanceRequest load(UUID id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("La solicitud no existe."));
    }

    private RequestRecord recordOf(MaintenanceRequest request) {
        return new RequestRecord(
                request, attachments.findConfirmed(request.id()), history.findByRequest(request.id()));
    }

    private void announce(String eventType, MaintenanceRequest request, Caller caller) {
        outbox.add(eventType, MaintenanceEvent.of(request), caller.context());
    }

    private LeaseSnapshot activeLeaseOfTenant(NewRequest command, Caller caller) {
        LeaseSnapshot lease = leases.find(command.leaseId(), caller)
                .orElseThrow(() -> new RuleViolationException("LEASE_NOT_FOUND", "El contrato no existe."));
        if (!lease.tenantUserId().equals(command.tenantUserId())) {
            throw new RuleViolationException("LEASE_TENANT_MISMATCH", "El contrato no es de ese inquilino.");
        }
        if (!lease.isActive()) {
            throw new RuleViolationException("LEASE_NOT_ACTIVE", "El contrato no está activo.");
        }
        return lease;
    }

    private static ClientKind channelOf(Caller caller) {
        return caller.context()
                .client()
                .filter(client -> client != ClientKind.JOB)
                .orElseThrow(() -> new ValidationException(
                        List.of(new FieldError("X-Client", "Debe ser web, admin o bot."))));
    }
}
