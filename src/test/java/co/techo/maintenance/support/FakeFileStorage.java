package co.techo.maintenance.support;

import co.techo.maintenance.attachment.Audience;
import co.techo.maintenance.attachment.FileStorage;
import co.techo.maintenance.attachment.SignedUrl;
import java.net.URI;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class FakeFileStorage implements FileStorage {

    private static final Instant EXPIRATION = Instant.parse("2026-12-01T17:15:00Z");

    private final Set<String> objects = new HashSet<>();

    public void receive(String uploadUrl) {
        objects.add(URI.create(uploadUrl).getPath().substring(1));
    }

    public void reset() {
        objects.clear();
    }

    @Override
    public SignedUrl uploadUrl(String objectKey, String contentType, Audience audience) {
        return signed(objectKey, audience);
    }

    @Override
    public SignedUrl downloadUrl(String objectKey, Audience audience) {
        return signed(objectKey, audience);
    }

    @Override
    public boolean exists(String objectKey) {
        return objects.contains(objectKey);
    }

    private static SignedUrl signed(String objectKey, Audience audience) {
        String host = audience.name().toLowerCase(Locale.ROOT);
        return new SignedUrl("https://" + host + ".files.test/" + objectKey, EXPIRATION);
    }
}
