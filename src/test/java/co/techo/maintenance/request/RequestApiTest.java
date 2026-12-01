package co.techo.maintenance.request;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.techo.maintenance.lease.LeaseSnapshot;
import co.techo.maintenance.support.ApiTest;
import java.util.concurrent.CompletableFuture;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RequestApiTest extends ApiTest {

    @ParameterizedTest
    @CsvSource({
        "otra.persona, ACTIVE, LEASE_TENANT_MISMATCH",
        "inquilino.demo, TERMINATED, LEASE_NOT_ACTIVE"
    })
    void refusesALeaseThatCannotBeUsedByTheTenant(String leaseTenant, String leaseStatus, String code)
            throws Exception {
        LeaseSnapshot lease = leases.register(leaseTenant, OWNER, leaseStatus);

        api.perform(as(TENANT, json(post("/requests"), creationBody(lease, TENANT))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void refusesALeaseThatDoesNotExist() throws Exception {
        LeaseSnapshot lease = leases.register(TENANT, OWNER, "ACTIVE");
        leases.reset();

        api.perform(as(TENANT, json(post("/requests"), creationBody(lease, TENANT))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LEASE_NOT_FOUND"));
    }

    @Test
    void reportsAnUnavailableContractsServiceAsAnUpstreamProblem() throws Exception {
        LeaseSnapshot lease = leases.register(TENANT, OWNER, "ACTIVE");
        leases.goDown();

        api.perform(as(TENANT, json(post("/requests"), creationBody(lease, TENANT))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("UPSTREAM_ERROR"))
                .andExpect(jsonPath("$.title").value("Servicio no disponible"));
    }

    @Test
    void describesEveryInvalidFieldAsAProblemDetail() throws Exception {
        api.perform(as(TENANT, json(post("/requests"), "{\"category\":\"GARDEN\",\"description\":\"  \"}"))
                        .header("X-Request-Id", "peticion-invalida"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(header().string("X-Request-Id", "peticion-invalida"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.requestId").value("peticion-invalida"))
                .andExpect(jsonPath("$.instance").value("/requests"))
                .andExpect(jsonPath("$.errors[*].field").value(Matchers.containsInAnyOrder(
                        "leaseId", "tenantUserId", "category", "priority", "description")));
    }

    @ParameterizedTest
    @CsvSource({"''", "job"})
    void needsAKnownClientToRecordTheChannel(String client) throws Exception {
        LeaseSnapshot lease = leases.register(TENANT, OWNER, "ACTIVE");

        api.perform(json(post("/requests"), creationBody(lease, TENANT))
                        .header("Remote-User", TENANT)
                        .header("X-Client", client))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("X-Client"));
    }

    @Test
    void needsAnIdentityToRecordWhoActs() throws Exception {
        String id = openRequest();

        api.perform(post("/requests/{id}/start", id))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void answersConflictToATransitionThatTheStateForbids() throws Exception {
        String id = openRequest();

        api.perform(as(TECHNICIAN, post("/requests/{id}/start", id)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"))
                .andExpect(jsonPath("$.detail").value("No puedes iniciar una solicitud que está abierta."));
    }

    @Test
    void requiresConfirmedEvidenceToClose() throws Exception {
        String id = inProgressRequest();
        confirmedAttachment(id, "REPORT");
        pendingAttachment(id, "EVIDENCE");

        api.perform(as(TECHNICIAN, json(post("/requests/{id}/closure", id), "{\"closingNotes\":\"Listo\"}")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("EVIDENCE_REQUIRED"));
        api.perform(get("/requests/{id}", id)).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void savesNothingWhenTheEventCannotBeStoredWithTheChange() throws Exception {
        LeaseSnapshot lease = leases.register(TENANT, OWNER, "ACTIVE");
        doThrow(new IllegalStateException("sin espacio")).when(outboxRepository).add(any());

        api.perform(as(TENANT, json(post("/requests"), creationBody(lease, TENANT))))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado."));

        api.perform(get("/requests")).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void refusesToOverwriteARequestThatChangedMeanwhile() throws Exception {
        String id = openRequest();
        doAnswer(invocation -> {
            CompletableFuture.runAsync(() -> database.update("update requests set version = version + 1")).join();
            return invocation.callRealMethod();
        }).when(outboxRepository).add(any());

        api.perform(as(ADMIN, json(
                        post("/requests/{id}/assignment", id), "{\"technicianUserId\":\"tecnico.demo\"}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        api.perform(get("/requests/{id}", id))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.history.length()").value(1));
    }

    @Test
    void filtersAndPaginatesRequests() throws Exception {
        String first = openRequest();
        String second = openRequest();
        String third = openRequest();
        assign(third, TECHNICIAN);

        api.perform(get("/requests").param("status", "OPEN").param("size", "1"))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.items[0].id").value(second));
        api.perform(get("/requests").param("status", "OPEN").param("size", "1").param("page", "1"))
                .andExpect(jsonPath("$.items[0].id").value(first));
        api.perform(get("/requests")
                        .param("technicianUserId", TECHNICIAN)
                        .param("tenantUserId", TENANT)
                        .param("ownerUserId", OWNER))
                .andExpect(jsonPath("$.items[*].id").value(Matchers.contains(third)));
        api.perform(get("/requests").param("unitId", "00000000-0000-0000-0000-000000000000"))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
        "/requests?size=101, size",
        "/requests?status=DONE, status",
        "/requests?unitId=abc, unitId",
        "/requests/abc, id"
    })
    void rejectsMalformedQueries(String path, String field) throws Exception {
        api.perform(get(path))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    @ParameterizedTest
    @CsvSource({
        "/requests/00000000-0000-0000-0000-000000000000, 404, NOT_FOUND",
        "/unknown, 404, NOT_FOUND",
        "/attachments/upload-url, 405, METHOD_NOT_ALLOWED"
    })
    void answersMissingResourcesWithProblemDetails(String path, int expected, String code) throws Exception {
        api.perform(get(path))
                .andExpect(status().is(expected))
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.code").value(code));
    }

    @ParameterizedTest
    @CsvSource({"'{', application/json, 400", "'texto', text/plain, 415"})
    void rejectsUnreadableBodies(String body, String contentType, int expected) throws Exception {
        api.perform(as(TENANT, post("/requests").contentType(contentType).content(body)))
                .andExpect(status().is(expected))
                .andExpect(content().contentType("application/problem+json"));
    }
}
