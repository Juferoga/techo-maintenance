package co.techo.maintenance.attachment;

import co.techo.maintenance.shared.UpstreamException;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

@Component
public class S3FileStorage implements FileStorage {

    private static final int NOT_FOUND = 404;
    private static final Duration CALL_TIMEOUT = Duration.ofSeconds(5);

    private final StorageProperties properties;
    private final S3Client client;
    private final S3Presigner browserSigner;
    private final S3Presigner internalSigner;

    public S3FileStorage(StorageProperties properties) {
        this.properties = properties;
        AwsCredentialsProvider credentials = credentials(properties);
        this.client = client(properties, credentials);
        this.internalSigner = signer(properties, credentials, properties.endpoint());
        this.browserSigner = signer(
                properties,
                credentials,
                isSet(properties.publicEndpoint()) ? properties.publicEndpoint() : properties.endpoint());
    }

    @Override
    public SignedUrl uploadUrl(String objectKey, String contentType, Audience audience) {
        PresignedPutObjectRequest signed = signerFor(audience).presignPutObject(presign -> presign
                .signatureDuration(properties.uploadLifetime())
                .putObjectRequest(put -> put
                        .bucket(properties.bucket())
                        .key(objectKey)
                        .contentType(contentType)));
        return new SignedUrl(signed.url().toExternalForm(), signed.expiration());
    }

    @Override
    public SignedUrl downloadUrl(String objectKey, Audience audience) {
        PresignedGetObjectRequest signed = signerFor(audience).presignGetObject(presign -> presign
                .signatureDuration(properties.downloadLifetime())
                .getObjectRequest(get -> get.bucket(properties.bucket()).key(objectKey)));
        return new SignedUrl(signed.url().toExternalForm(), signed.expiration());
    }

    @Override
    public boolean exists(String objectKey) {
        try {
            client.headObject(head -> head.bucket(properties.bucket()).key(objectKey));
            return true;
        } catch (S3Exception failure) {
            if (failure.statusCode() == NOT_FOUND) {
                return false;
            }
            throw unavailable(failure);
        } catch (SdkException failure) {
            throw unavailable(failure);
        }
    }

    @PreDestroy
    void close() {
        client.close();
        browserSigner.close();
        internalSigner.close();
    }

    private S3Presigner signerFor(Audience audience) {
        return audience == Audience.INTERNAL ? internalSigner : browserSigner;
    }

    private static UpstreamException unavailable(SdkException failure) {
        return UpstreamException.unavailable("No pudimos consultar el almacenamiento de archivos.", failure);
    }

    private static S3Client client(StorageProperties properties, AwsCredentialsProvider credentials) {
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentials)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .overrideConfiguration(override -> override.apiCallTimeout(CALL_TIMEOUT));
        if (isSet(properties.endpoint())) {
            builder.endpointOverride(URI.create(properties.endpoint())).forcePathStyle(true);
        }
        return builder.build();
    }

    private static S3Presigner signer(
            StorageProperties properties, AwsCredentialsProvider credentials, String endpoint) {
        S3Presigner.Builder builder = S3Presigner.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentials);
        if (isSet(endpoint)) {
            builder.endpointOverride(URI.create(endpoint))
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
        }
        return builder.build();
    }

    private static AwsCredentialsProvider credentials(StorageProperties properties) {
        if (isSet(properties.accessKey()) && isSet(properties.secretKey())) {
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(properties.accessKey(), properties.secretKey()));
        }
        return DefaultCredentialsProvider.builder().build();
    }

    private static boolean isSet(String value) {
        return value != null && !value.isBlank();
    }
}
