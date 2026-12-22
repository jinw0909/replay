package com.replay.infra.storage.s3;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.exception.SdkException;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final S3Properties properties;

    private static final Duration UPLOAD_EXPIRATION =
            Duration.ofMinutes(15);

    private static final Duration PLAYBACK_EXPIRATION =
            Duration.ofMinutes(30);

    public PresignedPutObjectRequest presignUpload(
            String key,
            String contentType,
            String sha256
    ) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .checksumSHA256(toBase64Checksum(sha256))
                .ifNoneMatch("*")
                .build();

        return s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder()
                        .signatureDuration(UPLOAD_EXPIRATION)
                        .putObjectRequest(request)
                        .build()
        );
    }

    public String presignPlayback(String key) {

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build();

        return s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                        .signatureDuration(PLAYBACK_EXPIRATION)
                        .getObjectRequest(request)
                        .build()
        ).url().toString();
    }

    public String presignOptionalImage(String key) {

        if (key == null || key.isBlank()) {
            return null;
        }

        try {

            return presignPlayback(key);

        } catch (SdkException error) {

            log.warn(
                    "Optional image signing failed: {}",
                    error.getClass().getSimpleName()
            );

            return null;
        }
    }

    public HeadObjectResponse getObjectMetadata(String key) {

        return s3Client.headObject(
                HeadObjectRequest.builder()
                        .bucket(properties.bucket())
                        .key(key)
                        .checksumMode(ChecksumMode.ENABLED)
                        .build()
        );
    }

    public void deleteObject(String key) {

        s3Client.deleteObject(
                DeleteObjectRequest.builder()
                        .bucket(properties.bucket())
                        .key(key)
                        .build()
        );
    }

    private String toBase64Checksum(String sha256) {
        return Base64.getEncoder().encodeToString(
                HexFormat.of().parseHex(sha256)
        );
    }

    public void uploadThumbnail(String key, byte[] bytes) {
        uploadJpeg(key, bytes);
    }

    public void uploadJpeg(String key, byte[] bytes) {

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType("image/jpeg")
                .build();

        s3Client.putObject(
                request,
                RequestBody.fromBytes(bytes)
        );
    }



}
