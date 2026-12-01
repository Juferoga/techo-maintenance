package co.techo.maintenance.attachment;

import co.techo.maintenance.shared.Caller;
import co.techo.maintenance.shared.TimeConfiguration;
import co.techo.maintenance.web.Input;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/attachments")
public class AttachmentController {

    private final AttachmentService service;
    private final AttachmentPresenter presenter;

    public AttachmentController(AttachmentService service, AttachmentPresenter presenter) {
        this.service = service;
        this.presenter = presenter;
    }

    @PostMapping("/upload-url")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadView requestUpload(Caller caller, @RequestBody UploadBody body) {
        PendingUpload upload = service.requestUpload(body.toCommand(), caller);
        return new UploadView(
                upload.attachmentId(),
                upload.signedUrl().url(),
                TimeConfiguration.local(upload.signedUrl().expiresAt()));
    }

    @PostMapping("/{id}/confirmation")
    public AttachmentView confirm(
            @PathVariable String id, Caller caller, @RequestBody ConfirmationBody body) {
        Attachment confirmed = service.confirm(Input.pathId(id), body.request(), caller);
        return presenter.present(confirmed, caller.context());
    }
}
