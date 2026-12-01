package co.techo.maintenance.outbox;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

class EventRoutes {

    private final Map<String, List<String>> queuesByEventType;
    private final Map<String, String> urlsByQueue;

    private EventRoutes(Map<String, List<String>> queuesByEventType, Map<String, String> urlsByQueue) {
        this.queuesByEventType = queuesByEventType;
        this.urlsByQueue = urlsByQueue;
    }

    static EventRoutes load(Path file, List<String> queueUrls, ObjectMapper mapper) {
        try {
            Map<String, List<String>> routes = mapper.readValue(file.toFile(), new TypeReference<>() {
            });
            Map<String, String> urls = queueUrls.stream()
                    .filter(url -> !url.isBlank())
                    .collect(Collectors.toMap(EventRoutes::queueName, Function.identity()));
            return new EventRoutes(routes, urls);
        } catch (IOException failure) {
            throw new UncheckedIOException("No se pudo leer la tabla de rutas " + file, failure);
        }
    }

    List<String> queueUrlsFor(String eventType) {
        List<String> queues = queuesByEventType.getOrDefault(eventType, List.of());
        if (queues.isEmpty()) {
            throw new IllegalStateException("No hay ruta para el evento " + eventType);
        }
        return queues.stream().map(this::urlOf).toList();
    }

    private String urlOf(String queue) {
        String url = urlsByQueue.get(queue);
        if (url == null) {
            throw new IllegalStateException("Falta la URL de la cola " + queue);
        }
        return url;
    }

    private static String queueName(String url) {
        String path = URI.create(url).getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
