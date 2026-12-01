package co.techo.maintenance.request;

import co.techo.maintenance.shared.TimeConfiguration;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.OffsetDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record HistoryView(
        RequestStatus fromStatus,
        RequestStatus toStatus,
        String changedBy,
        String note,
        OffsetDateTime changedAt) {

    static HistoryView of(StatusChange change) {
        return new HistoryView(
                change.fromStatus(),
                change.toStatus(),
                change.changedBy(),
                change.note(),
                TimeConfiguration.local(change.changedAt()));
    }
}
