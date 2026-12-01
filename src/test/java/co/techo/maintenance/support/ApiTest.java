package co.techo.maintenance.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.techo.maintenance.lease.LeaseSnapshot;
import co.techo.maintenance.outbox.OutboxRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability(tracing = false)
@ActiveProfiles("test")
@Import(TestDoubles.class)
public abstract class ApiTest {

    protected static final String TENANT = "inquilino.demo";
    protected static final String OWNER = "propietario.demo";
    protected static final String TECHNICIAN = "tecnico.demo";
    protected static final String ADMIN = "admin.demo";

    @Autowired
    protected MockMvc api;
    @Autowired
    protected JdbcTemplate database;
    @Autowired
    protected FakeLeaseDirectory leases;
    @Autowired
    protected FakeFileStorage files;
    @Autowired
    protected RecordingEventPublisher publisher;
    @MockitoSpyBean
    protected OutboxRepository outboxRepository;

    @BeforeEach
    void emptyState() {
        for (String table : new String[] {"attachments", "status_history", "outbox_events", "requests"}) {
            database.update("delete from " + table);
        }
        leases.reset();
        files.reset();
        publisher.reset();
    }

    protected static MockHttpServletRequestBuilder as(String user, MockHttpServletRequestBuilder request) {
        return request.header("Remote-User", user).header("X-Client", "web");
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static String creationBody(LeaseSnapshot lease, String tenant) {
        return """
                {"leaseId":"%s","tenantUserId":"%s","category":"PLUMBING","priority":"HIGH",
                 "description":"Gotea el lavaplatos de ejemplo"}
                """.formatted(lease.id(), tenant);
    }

    protected String openRequest() throws Exception {
        LeaseSnapshot lease = leases.register(TENANT, OWNER, "ACTIVE");
        String response = api.perform(as(TENANT, json(post("/requests"), creationBody(lease, TENANT))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    protected String inProgressRequest() throws Exception {
        String id = openRequest();
        assign(id, TECHNICIAN);
        api.perform(as(TECHNICIAN, post("/requests/{id}/start", id))).andExpect(status().isOk());
        return id;
    }

    protected void assign(String id, String technician) throws Exception {
        api.perform(as(ADMIN, json(
                        post("/requests/{id}/assignment", id),
                        "{\"technicianUserId\":\"" + technician + "\"}")))
                .andExpect(status().isOk());
    }

    protected static String uploadBody(String requestId, String kind, String contentType) {
        return """
                {"requestId":"%s","kind":"%s","fileName":"foto-de-ejemplo","contentType":"%s"}
                """.formatted(requestId, kind, contentType);
    }

    protected String pendingAttachment(String requestId, String kind) throws Exception {
        return api.perform(as(TECHNICIAN, json(
                        post("/attachments/upload-url"), uploadBody(requestId, kind, "image/png"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    protected String confirmedAttachment(String requestId, String kind) throws Exception {
        String upload = pendingAttachment(requestId, kind);
        files.receive(JsonPath.read(upload, "$.uploadUrl"));
        String attachmentId = JsonPath.read(upload, "$.attachmentId");
        api.perform(confirmation(attachmentId, requestId)).andExpect(status().isOk());
        return attachmentId;
    }

    protected static MockHttpServletRequestBuilder confirmation(String attachmentId, String requestId) {
        return confirmationBy(TECHNICIAN, attachmentId, requestId);
    }

    protected static MockHttpServletRequestBuilder confirmationBy(
            String user, String attachmentId, String requestId) {
        return as(user, json(
                post("/attachments/{id}/confirmation", attachmentId),
                "{\"requestId\":\"" + requestId + "\"}"));
    }
}
