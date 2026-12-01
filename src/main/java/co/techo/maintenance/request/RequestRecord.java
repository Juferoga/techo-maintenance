package co.techo.maintenance.request;

import co.techo.maintenance.attachment.Attachment;
import java.util.List;

public record RequestRecord(MaintenanceRequest request, List<Attachment> attachments, List<StatusChange> history) {
}
