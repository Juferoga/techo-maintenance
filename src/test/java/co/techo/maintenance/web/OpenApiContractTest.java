package co.techo.maintenance.web;

import static org.assertj.core.api.Assertions.assertThat;

import co.techo.maintenance.support.ApiTest;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

class OpenApiContractTest extends ApiTest {

    private static final Set<String> OPERATIONAL = Set.of("GET /health", "GET /metrics");
    private static final Set<String> VERBS = Set.of("get", "post", "put", "patch", "delete");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void documentsExactlyTheRoutesThatTheServiceAnswers() throws IOException {
        Set<String> served = new TreeSet<>(OPERATIONAL);
        mappings.getHandlerMethods().forEach((mapping, method) -> {
            if (method.getBeanType().getPackageName().startsWith("co.techo.")) {
                mapping.getMethodsCondition().getMethods().forEach(verb ->
                        mapping.getPatternValues().forEach(path -> served.add(verb.name() + " " + path)));
            }
        });

        assertThat(documented()).containsExactlyElementsOf(served);
    }

    private static Set<String> documented() throws IOException {
        try (Reader reader = Files.newBufferedReader(Path.of("openapi/openapi.yaml"))) {
            Map<String, Map<String, Map<String, Object>>> document = new Yaml().load(reader);
            Set<String> routes = new TreeSet<>();
            document.get("paths").forEach((path, operations) -> operations.keySet().stream()
                    .filter(VERBS::contains)
                    .forEach(verb -> routes.add(verb.toUpperCase(Locale.ROOT) + " " + path)));
            return routes;
        }
    }
}
