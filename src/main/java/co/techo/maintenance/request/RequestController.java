package co.techo.maintenance.request;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.commons.trace.RequestContext;
import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.web.Input;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/requests")
public class RequestController {

    private final RequestService service;
    private final RequestPresenter presenter;

    public RequestController(RequestService service, RequestPresenter presenter) {
        this.service = service;
        this.presenter = presenter;
    }

    @GetMapping
    public Page<RequestView> list(
            @RequestParam(required = false) String tenantUserId,
            @RequestParam(required = false) String ownerUserId,
            @RequestParam(required = false) String technicianUserId,
            @RequestParam(required = false) String unitId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        Input input = new Input();
        RequestFilter filter = new RequestFilter(
                tenantUserId,
                ownerUserId,
                technicianUserId,
                unitId == null ? null : input.uuid("unitId", unitId),
                status == null ? null : input.option("status", status, RequestStatus.class));
        input.verify();
        return service.search(filter, PageRequest.parse(page, size)).map(RequestView::of);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestDetailView create(Caller caller, @RequestBody CreateRequestBody body) {
        return presenter.detail(service.create(body.toCommand(), caller), caller.context());
    }

    @GetMapping("/{id}")
    public RequestDetailView find(@PathVariable String id, RequestContext context) {
        return presenter.detail(service.find(Input.pathId(id)), context);
    }

    @PostMapping("/{id}/assignment")
    public RequestDetailView assign(@PathVariable String id, Caller caller, @RequestBody AssignmentBody body) {
        return presenter.detail(service.assign(Input.pathId(id), body.technician(), caller), caller.context());
    }

    @PostMapping("/{id}/start")
    public RequestDetailView start(@PathVariable String id, Caller caller) {
        return presenter.detail(service.start(Input.pathId(id), caller), caller.context());
    }

    @PostMapping("/{id}/closure")
    public RequestDetailView close(@PathVariable String id, Caller caller, @RequestBody ClosureBody body) {
        return presenter.detail(service.close(Input.pathId(id), body.notes(), caller), caller.context());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable String id, Caller caller) {
        service.cancel(Input.pathId(id), caller);
    }
}
