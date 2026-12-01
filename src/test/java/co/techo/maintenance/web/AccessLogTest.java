package co.techo.maintenance.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import co.techo.maintenance.support.ApiTest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AccessLogTest extends ApiTest {

    @Autowired
    private ObjectMapper mapper;

    @ParameterizedTest
    @CsvSource({
        "/requests/{value}, /requests/{id}, 404",
        "/private/{value}, unmatched, 404"
    })
    void writesOneJsonLinePerRequestWithoutWhatItCarried(
            String path, String route, int status, CapturedOutput output) throws Exception {
        String secret = "00000000-0000-0000-0000-0000000000aa";

        api.perform(as("persona.reservada", get(path, secret))
                .param("tenantUserId", "persona.reservada")
                .header("X-Request-Id", "seguimiento-de-ejemplo"));

        assertThat(output.getOut().lines().filter(line -> line.contains("seguimiento-de-ejemplo")))
                .singleElement()
                .satisfies(line -> {
                    JsonNode entry = mapper.readTree(line);
                    assertThat(entry.get("requestId").asText()).isEqualTo("seguimiento-de-ejemplo");
                    assertThat(entry.get("method").asText()).isEqualTo("GET");
                    assertThat(entry.get("route").asText()).isEqualTo(route);
                    assertThat(entry.get("status").intValue()).isEqualTo(status);
                    assertThat(entry.get("durationMs").isIntegralNumber()).isTrue();
                    assertThat(line).doesNotContain(secret, "persona.reservada");
                });
        assertThat(output.getOut()).doesNotContain("/private/" + secret);
    }

    @Test
    void staysQuietAboutHealthAndMetrics(CapturedOutput output) throws Exception {
        api.perform(get("/health").header("X-Request-Id", "sondeo-de-salud"));
        api.perform(get("/metrics").header("X-Request-Id", "sondeo-de-metricas"));

        assertThat(accessEntries(output)).isEmpty();
    }

    private List<JsonNode> accessEntries(CapturedOutput output) {
        return output.getOut().lines()
                .filter(line -> line.contains(AccessLogFilter.class.getName()))
                .map(this::parse)
                .toList();
    }

    private JsonNode parse(String line) {
        try {
            return mapper.readTree(line);
        } catch (JsonProcessingException failure) {
            throw new AssertionError("La línea no es JSON: " + line, failure);
        }
    }
}
