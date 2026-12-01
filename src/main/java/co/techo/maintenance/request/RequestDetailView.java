package co.techo.maintenance.request;

import co.techo.maintenance.attachment.AttachmentView;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RequestDetailView(
        @JsonUnwrapped RequestView request,
        String closingNotes,
        List<AttachmentView> attachments,
        List<HistoryView> history) {
}
