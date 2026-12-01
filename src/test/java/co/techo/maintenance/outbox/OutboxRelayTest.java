package co.techo.maintenance.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import co.techo.commons.events.EventEnvelope;
import co.techo.maintenance.support.ApiTest;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OutboxRelayTest extends ApiTest {

    @Autowired
    private OutboxRelay relay;

    @Autowired
    private MeterRegistry meters;

    @Test
    void keepsAnEventPendingUntilTheQueueAcceptsIt() throws Exception {
        openRequest();
        openRequest();
        publisher.failing(true);
        double publishedBefore = count("outbox.published");
        double failedBefore = count("outbox.failed");

        relay.publishPending();

        assertThat(rows()).extracting(row -> row.get("published_at")).containsOnlyNulls();
        assertThat(rows()).extracting(row -> row.get("attempts")).containsExactlyInAnyOrder(1, 0);
        assertThat(rows()).extracting(row -> (String) row.get("last_error"))
                .filteredOn(error -> error != null)
                .singleElement()
                .asString()
                .contains("cola caída");

        publisher.failing(false);
        relay.publishPending();

        assertThat(publisher.published()).extracting(EventEnvelope::eventId).doesNotHaveDuplicates().hasSize(2);
        assertThat(rows()).extracting(row -> row.get("published_at")).doesNotContainNull();
        assertThat(rows()).extracting(row -> row.get("last_error")).containsOnlyNulls();
        assertThat(count("outbox.failed") - failedBefore).isEqualTo(1);
        assertThat(count("outbox.published") - publishedBefore).isEqualTo(2);
    }

    @Test
    void doesNotPublishAnEventTwice() throws Exception {
        openRequest();

        relay.publishPending();
        relay.publishPending();

        assertThat(publisher.published()).hasSize(1);
    }

    private double count(String counter) {
        return meters.counter(counter).count();
    }

    private List<Map<String, Object>> rows() {
        return database.queryForList("select published_at, attempts, last_error from outbox_events");
    }
}
