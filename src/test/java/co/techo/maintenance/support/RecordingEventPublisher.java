package co.techo.maintenance.support;

import co.techo.commons.events.EventEnvelope;
import co.techo.commons.events.EventPublisher;
import java.util.ArrayList;
import java.util.List;

public class RecordingEventPublisher implements EventPublisher {

    private final List<EventEnvelope<?>> published = new ArrayList<>();
    private boolean failing;

    @Override
    public void publish(EventEnvelope<?> event) {
        if (failing) {
            throw new IllegalStateException("cola caída");
        }
        published.add(event);
    }

    public List<EventEnvelope<?>> published() {
        return published;
    }

    public void failing(boolean value) {
        failing = value;
    }

    public void reset() {
        failing = false;
        published.clear();
    }
}
