package co.techo.maintenance.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.techo.maintenance.support.ApiTest;
import jakarta.servlet.RequestDispatcher;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class OperationalEndpointsTest extends ApiTest {

    @Test
    void reportsHealth() throws Exception {
        api.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", org.springframework.test.json.JsonCompareMode.STRICT));
    }

    @Test
    void exposesPrometheusMetricsIncludingTheDependencyCircuit() throws Exception {
        api.perform(get("/metrics"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/plain"))
                .andExpect(content().string(Matchers.allOf(
                        Matchers.containsString("resilience4j_circuitbreaker_state{"),
                        Matchers.containsString("resilience4j_retry_calls"),
                        Matchers.containsString("\noutbox_published_total "),
                        Matchers.containsString("\noutbox_failed_total "),
                        Matchers.containsString("jvm_memory_used_bytes"))));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /error",
        "POST, /error",
        "DELETE, /error",
        "GET, /unknown",
        "POST, /unknown",
        "GET, /actuator",
        "GET, /actuator/health",
        "GET, /actuator/prometheus"
    })
    void answersUnknownRoutesWithANotFoundProblem(String method, String path) throws Exception {
        api.perform(request(HttpMethod.valueOf(method), path).accept(MediaType.TEXT_HTML, MediaType.ALL))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.instance").value(path))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    @Test
    void describesAFailureForwardedByTheServerAsAProblem() throws Exception {
        api.perform(get("/error")
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500)
                        .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/requests"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.instance").value("/requests"));
    }
}
