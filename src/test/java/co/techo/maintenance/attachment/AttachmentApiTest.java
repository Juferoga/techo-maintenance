package co.techo.maintenance.attachment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.techo.maintenance.support.ApiTest;
import com.jayway.jsonpath.JsonPath;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AttachmentApiTest extends ApiTest {

    @Test
    void offersAnUploadUrlInsideTheFolderOfTheRequest() throws Exception {
        String id = openRequest();

        api.perform(as(TENANT, json(post("/attachments/upload-url"), uploadBody(id, "REPORT", "image/jpeg"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadUrl").value(Matchers.allOf(
                        Matchers.startsWith("https://browser.files.test/maintenance/" + id + "/"),
                        Matchers.endsWith(".jpg"))))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-01T12:15:00-05:00"));
    }

    @ParameterizedTest
    @CsvSource({"application/pdf", "image/gif", "''"})
    void onlyAcceptsPhotos(String contentType) throws Exception {
        String id = openRequest();

        api.perform(as(TENANT, json(post("/attachments/upload-url"), uploadBody(id, "REPORT", contentType))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("contentType"));
    }

    @Test
    void showsOnlyThePhotosWhoseUploadWasConfirmed() throws Exception {
        String id = openRequest();
        pendingAttachment(id, "REPORT");
        String confirmed = confirmedAttachment(id, "REPORT");

        api.perform(get("/requests/{id}", id))
                .andExpect(jsonPath("$.attachments[*].id").value(Matchers.contains(confirmed)))
                .andExpect(jsonPath("$.attachments[0].contentType").value("image/png"))
                .andExpect(jsonPath("$.attachments[0].url")
                        .value(Matchers.startsWith("https://browser.files.test/")));
    }

    @Test
    void signsForTheInternalNetworkWhenTheBotAsks() throws Exception {
        String id = openRequest();
        confirmedAttachment(id, "REPORT");

        api.perform(get("/requests/{id}", id).header("X-Client", "bot"))
                .andExpect(jsonPath("$.attachments[0].url")
                        .value(Matchers.startsWith("https://internal.files.test/")));
    }

    @Test
    void refusesToConfirmAPhotoThatNeverArrived() throws Exception {
        String id = openRequest();
        String attachmentId = JsonPath.read(pendingAttachment(id, "REPORT"), "$.attachmentId");

        api.perform(confirmation(attachmentId, id))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UPLOAD_NOT_FOUND"));
    }

    @Test
    void confirmingTwiceGivesTheSamePhotoEvenAfterTheRequestIsOver() throws Exception {
        String id = openRequest();
        String attachmentId = confirmedAttachment(id, "REPORT");
        api.perform(as(TENANT, delete("/requests/{id}", id))).andExpect(status().isNoContent());

        api.perform(confirmation(attachmentId, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(attachmentId))
                .andExpect(jsonPath("$.kind").value("REPORT"));
    }

    @Test
    void refusesNewOrPendingPhotosOnceTheRequestIsOver() throws Exception {
        String id = openRequest();
        String upload = pendingAttachment(id, "REPORT");
        files.receive(JsonPath.read(upload, "$.uploadUrl"));
        api.perform(as(TENANT, delete("/requests/{id}", id))).andExpect(status().isNoContent());

        api.perform(confirmation(JsonPath.read(upload, "$.attachmentId"), id))
                .andExpect(status().isConflict());
        api.perform(as(TENANT, json(post("/attachments/upload-url"), uploadBody(id, "REPORT", "image/webp"))))
                .andExpect(status().isConflict());
    }

    @Test
    void answersNotFoundForUnknownRequestsAndPhotos() throws Exception {
        String unknown = "00000000-0000-0000-0000-000000000000";

        api.perform(as(TENANT, json(post("/attachments/upload-url"), uploadBody(unknown, "REPORT", "image/png"))))
                .andExpect(status().isNotFound());
        api.perform(confirmation(unknown, unknown)).andExpect(status().isNotFound());
    }

    @Test
    void doesNotConfirmThePhotoOfAnotherRequest() throws Exception {
        String own = openRequest();
        String foreign = openRequest();
        String upload = pendingAttachment(foreign, "REPORT");
        files.receive(JsonPath.read(upload, "$.uploadUrl"));
        String attachmentId = JsonPath.read(upload, "$.attachmentId");

        api.perform(confirmation(attachmentId, own))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.url").doesNotExist());

        api.perform(get("/requests/{id}", foreign)).andExpect(jsonPath("$.attachments").isEmpty());
        api.perform(get("/requests/{id}", own)).andExpect(jsonPath("$.attachments").isEmpty());
    }

    @Test
    void doesNotRevealAConfirmedPhotoThroughAnotherRequest() throws Exception {
        String own = openRequest();
        String attachmentId = confirmedAttachment(openRequest(), "REPORT");

        api.perform(confirmation(attachmentId, own))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.url").doesNotExist());
    }

    @Test
    void onlyLetsWhoCreatedThePhotoConfirmIt() throws Exception {
        String id = openRequest();
        String upload = pendingAttachment(id, "REPORT");
        files.receive(JsonPath.read(upload, "$.uploadUrl"));
        String attachmentId = JsonPath.read(upload, "$.attachmentId");

        api.perform(confirmationBy(TENANT, attachmentId, id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        api.perform(get("/requests/{id}", id)).andExpect(jsonPath("$.attachments").isEmpty());

        api.perform(confirmation(attachmentId, id)).andExpect(status().isOk());
        api.perform(confirmationBy(TENANT, attachmentId, id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.url").doesNotExist());
    }

    @Test
    void needsAnIdentityToConfirmAPhoto() throws Exception {
        String id = openRequest();
        String upload = pendingAttachment(id, "REPORT");
        files.receive(JsonPath.read(upload, "$.uploadUrl"));

        api.perform(json(
                        post("/attachments/{id}/confirmation", JsonPath.<String>read(upload, "$.attachmentId")),
                        "{\"requestId\":\"" + id + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        api.perform(get("/requests/{id}", id)).andExpect(jsonPath("$.attachments").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"''", "{}", "'{\"requestId\":\"abc\"}'"})
    void needsToKnowTheRequestOfThePhotoToConfirmIt(String body) throws Exception {
        String id = openRequest();
        String upload = pendingAttachment(id, "REPORT");
        files.receive(JsonPath.read(upload, "$.uploadUrl"));

        api.perform(as(TECHNICIAN, json(
                        post("/attachments/{id}/confirmation", JsonPath.<String>read(upload, "$.attachmentId")),
                        body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        api.perform(get("/requests/{id}", id)).andExpect(jsonPath("$.attachments").isEmpty());
    }
}
