package co.techo.maintenance.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "techo.events.relay-enabled", havingValue = "true")
public class OutboxSchedule {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxSchedule.class);

    private final OutboxRelay relay;

    public OutboxSchedule(OutboxRelay relay) {
        this.relay = relay;
    }

    @Scheduled(fixedDelayString = "${techo.events.relay-delay}")
    void publishPending() {
        try {
            relay.publishPending();
        } catch (RuntimeException failure) {
            LOG.warn("El relevo del outbox no pudo trabajar: {}", failure.getMessage());
        }
    }
}
