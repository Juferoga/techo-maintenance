package co.techo.maintenance.attachment;

import java.time.Instant;

public record SignedUrl(String url, Instant expiresAt) {
}
