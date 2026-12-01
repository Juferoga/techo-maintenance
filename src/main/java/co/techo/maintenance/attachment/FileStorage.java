package co.techo.maintenance.attachment;

public interface FileStorage {

    SignedUrl uploadUrl(String objectKey, String contentType, Audience audience);

    SignedUrl downloadUrl(String objectKey, Audience audience);

    boolean exists(String objectKey);
}
