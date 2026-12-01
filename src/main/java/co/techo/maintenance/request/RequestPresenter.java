package co.techo.maintenance.request;

import co.techo.commons.trace.RequestContext;
import co.techo.maintenance.attachment.AttachmentPresenter;
import org.springframework.stereotype.Component;

@Component
public class RequestPresenter {

    private final AttachmentPresenter attachments;

    public RequestPresenter(AttachmentPresenter attachments) {
        this.attachments = attachments;
    }

    public RequestDetailView detail(RequestRecord record, RequestContext context) {
        return new RequestDetailView(
                RequestView.of(record.request()),
                record.request().closingNotes(),
                record.attachments().stream()
                        .map(attachment -> attachments.present(attachment, context))
                        .toList(),
                record.history().stream().map(HistoryView::of).toList());
    }
}
