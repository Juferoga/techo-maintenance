package co.techo.maintenance.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.techo.maintenance.shared.UpstreamException;
import co.techo.maintenance.support.StubServer;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class S3FileStorageTest {

    private static final String KEY = "maintenance/solicitud/foto.png";

    private StubServer s3;
    private S3FileStorage storage;

    @AfterEach
    void stop() {
        if (storage != null) {
            storage.close();
        }
        if (s3 != null) {
            s3.close();
        }
    }

    @Test
    void signsUploadsForTheAddressThatWillBeUsed() {
        connect(200);

        SignedUrl browser = storage.uploadUrl(KEY, "image/png", Audience.BROWSER);
        SignedUrl internal = storage.uploadUrl(KEY, "image/png", Audience.INTERNAL);

        assertThat(browser.url()).startsWith("https://files.example.test:8443/techo-files/" + KEY + "?");
        assertThat(internal.url()).startsWith(s3.url() + "/techo-files/" + KEY + "?");
        assertThat(URI.create(browser.url()).getQuery())
                .contains("X-Amz-SignedHeaders=content-type;host", "X-Amz-Expires=900", "X-Amz-Signature=")
                .doesNotContain("checksum");
        assertThat(s3.received()).isEmpty();
    }

    @Test
    void signsDownloads() {
        connect(200);

        assertThat(storage.downloadUrl(KEY, Audience.BROWSER).url())
                .startsWith("https://files.example.test:8443/techo-files/" + KEY + "?")
                .contains("X-Amz-Signature=");
    }

    @Test
    void findsAnUploadedObjectThroughTheInternalAddress() {
        connect(200);

        assertThat(storage.exists(KEY)).isTrue();
        assertThat(s3.received()).singleElement().satisfies(request -> {
            assertThat(request.method()).isEqualTo("HEAD");
            assertThat(request.path()).isEqualTo("/techo-files/" + KEY);
        });
    }

    @Test
    void knowsThatAMissingObjectWasNotUploaded() {
        connect(404);

        assertThat(storage.exists(KEY)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 500})
    void doesNotMistakeAStorageFailureForAMissingObject(int status) {
        connect(status);

        assertThatThrownBy(() -> storage.exists(KEY)).isInstanceOf(UpstreamException.class);
    }

    private void connect(int status) {
        s3 = StubServer.start(request -> StubServer.Reply.json(status, ""));
        storage = new S3FileStorage(new StorageProperties(
                s3.url().toString(),
                "https://files.example.test:8443",
                "techo-files",
                "us-east-1",
                "clave-de-ejemplo",
                "secreto-de-ejemplo",
                Duration.ofMinutes(15),
                Duration.ofMinutes(15)));
    }
}
