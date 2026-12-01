package co.techo.maintenance.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.techo.commons.events.EventEnvelope;
import co.techo.maintenance.lease.LeaseSnapshot;
import co.techo.maintenance.outbox.OutboxRelay;
import co.techo.maintenance.support.ApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RequestLifecycleTest extends ApiTest {

    @Autowired
    private OutboxRelay relay;

    @Test
    void createsAnOpenRequestWithTheDataOfTheLease() throws Exception {
        LeaseSnapshot lease = leases.register(TENANT, OWNER, "ACTIVE");

        api.perform(json(post("/requests"), creationBody(lease, TENANT))
                        .header("Remote-User", TENANT)
                        .header("X-Client", "bot")
                        .header("X-Request-Id", "peticion-de-ejemplo"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.channel").value("bot"))
                .andExpect(jsonPath("$.unitId").value(lease.unitId().toString()))
                .andExpect(jsonPath("$.ownerUserId").value(OWNER))
                .andExpect(jsonPath("$.technicianUserId").doesNotExist())
                .andExpect(jsonPath("$.closedAt").doesNotExist())
                .andExpect(jsonPath("$.createdAt").value(org.hamcrest.Matchers.endsWith("-05:00")))
                .andExpect(jsonPath("$.attachments").isEmpty())
                .andExpect(jsonPath("$.history[0].toStatus").value("OPEN"))
                .andExpect(jsonPath("$.history[0].fromStatus").doesNotExist())
                .andExpect(jsonPath("$.history[0].changedBy").value(TENANT));

        relay.publishPending();

        assertThat(publisher.published()).singleElement().satisfies(event -> {
            assertThat(event.eventType()).isEqualTo("maintenance.created");
            assertThat(event.source()).isEqualTo("maintenance");
            assertThat(event.version()).isEqualTo(1);
            assertThat(event.requestId()).isEqualTo("peticion-de-ejemplo");
            assertThat(data(event).get("technicianUserId").isNull()).isTrue();
            assertThat(data(event).get("status").asText()).isEqualTo("OPEN");
        });
    }

    @Test
    void closesAnAttendedRequestKeepingItsHistoryAndAnnouncingEachMilestone() throws Exception {
        String id = inProgressRequest();
        confirmedAttachment(id, "EVIDENCE");

        api.perform(as(TECHNICIAN, json(
                        post("/requests/{id}/closure", id), "{\"closingNotes\":\"Cambié el sifón\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closingNotes").value("Cambié el sifón"))
                .andExpect(jsonPath("$.closedAt").exists());

        api.perform(get("/requests/{id}", id))
                .andExpect(jsonPath("$.technicianUserId").value(TECHNICIAN))
                .andExpect(jsonPath("$.history[*].toStatus").value(org.hamcrest.Matchers.contains(
                        "OPEN", "ASSIGNED", "IN_PROGRESS", "CLOSED")))
                .andExpect(jsonPath("$.history[3].fromStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.history[3].changedBy").value(TECHNICIAN))
                .andExpect(jsonPath("$.attachments[0].kind").value("EVIDENCE"));

        relay.publishPending();

        assertThat(publisher.published())
                .extracting(EventEnvelope::eventType)
                .containsExactly("maintenance.created", "maintenance.assigned", "maintenance.closed");
        assertThat(data(publisher.published().get(2)).get("technicianUserId").asText()).isEqualTo(TECHNICIAN);
    }

    @Test
    void reassignsAnAssignedRequestAndAnnouncesItAgain() throws Exception {
        String id = openRequest();
        assign(id, TECHNICIAN);
        assign(id, "tecnica.suplente");

        String detail = api.perform(get("/requests/{id}", id)).andReturn().getResponse().getContentAsString();
        relay.publishPending();

        assertThat(JsonPath.<String>read(detail, "$.technicianUserId")).isEqualTo("tecnica.suplente");
        assertThat(publisher.published())
                .extracting(EventEnvelope::eventType)
                .containsExactly("maintenance.created", "maintenance.assigned", "maintenance.assigned");
    }

    @Test
    void cancelsAPendingRequestWithoutAnnouncingIt() throws Exception {
        String id = openRequest();

        api.perform(as(TENANT, delete("/requests/{id}", id))).andExpect(status().isNoContent());

        api.perform(get("/requests/{id}", id))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.history[1].toStatus").value("CANCELLED"));
        relay.publishPending();
        assertThat(publisher.published()).hasSize(1);
    }

    private static JsonNode data(EventEnvelope<?> event) {
        return (JsonNode) event.data();
    }
}
