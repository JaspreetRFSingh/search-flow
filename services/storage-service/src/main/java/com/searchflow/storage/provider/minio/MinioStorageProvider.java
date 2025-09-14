package com.searchflow.storage.provider.minio;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.common.storage.StorageProvider;
import com.searchflow.common.storage.StorageType;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveBucketArgs;
import io.minio.RemoveObjectArgs;
import io.minio.SetBucketPolicyArgs;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class MinioStorageProvider implements StorageProvider {

    private final MinioClient minioClient;

    @Value("${searchflow.minio.bucket-name:searchflow-documents}")
    private String bucketName;

    @Value("${searchflow.minio.presigned-url-expiry:3600}")
    private int presignedUrlExpirySeconds;

    @Override
    public StorageType getType() {
        return StorageType.OBJECT_STORAGE;
    }

    @Override
    public String getProviderName() {
        return "minio";
    }

    public void initializeBucket() {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucketName).build());
            if (!exists) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(bucketName).build());
                log.info("Created MinIO bucket: {}", bucketName);

                // Set read policy for public access to documents
                String policy = """
                        {
                          "Version": "2012-10-17",
                          "Statement": [
                            {
                              "Effect": "Allow",
                              "Principal": {"AWS": ["*"]},
                              "Action": ["s3:GetObject"],
                              "Resource": ["arn:aws:s3:::%s/*"]
                            }
                          ]
                        }
                        """.formatted(bucketName);

                minioClient.setBucketPolicy(
                        SetBucketPolicyArgs.builder()
                                .bucket(bucketName)
                                .config(policy)
                                .build());
            }
        } catch (Exception e) {
            log.error("Failed to initialize MinIO bucket: {}", bucketName, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to initialize MinIO bucket: " + bucketName, e);
        }
    }

    @Override
    public Document save(Document document) {
        log.debug("Uploading document content to MinIO: id={}", document.getId());
        if (document.getContent() == null || document.getContent().isEmpty()) {
            return document;
        }

        try {
            String objectKey = getObjectKey(document);
            byte[] contentBytes = document.getContent().getBytes(StandardCharsets.UTF_8);

            try (InputStream stream = new ByteArrayInputStream(contentBytes)) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(bucketName)
                                .object(objectKey)
                                .stream(stream, contentBytes.length, -1)
                                .contentType(document.getContentType() != null
                                        ? document.getContentType() : "application/octet-stream")
                                .build());
            }

            log.info("Uploaded document to MinIO: bucket={}, key={}", bucketName, objectKey);
            return document;
        } catch (Exception e) {
            log.error("Failed to upload document to MinIO: id={}", document.getId(), e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to upload document to MinIO", e);
        }
    }

    public String uploadFile(String objectKey, InputStream stream, long size, String contentType) {
        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .stream(stream, size, -1)
                            .contentType(contentType)
                            .build());
            log.info("Uploaded file to MinIO: bucket={}, key={}", bucketName, objectKey);
            return objectKey;
        } catch (Exception e) {
            log.error("Failed to upload file to MinIO: key={}", objectKey, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to upload file to MinIO", e);
        }
    }

    public InputStream downloadFile(String objectKey) {
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .build());
        } catch (Exception e) {
            log.error("Failed to download file from MinIO: key={}", objectKey, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to download file from MinIO: " + objectKey, e);
        }
    }

    public String getPresignedUrl(String objectKey) {
        return getPresignedUrl(objectKey, presignedUrlExpirySeconds);
    }

    public String getPresignedUrl(String objectKey, int expirySeconds) {
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucketName)
                            .object(objectKey)
                            .expiry(expirySeconds, TimeUnit.SECONDS)
                            .build());
        } catch (Exception e) {
            log.error("Failed to generate presigned URL for: key={}", objectKey, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to generate presigned URL", e);
        }
    }

    public void deleteFile(String objectKey) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .build());
            log.info("Deleted file from MinIO: bucket={}, key={}", bucketName, objectKey);
        } catch (Exception e) {
            log.error("Failed to delete file from MinIO: key={}", objectKey, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to delete file from MinIO", e);
        }
    }

    private String getObjectKey(Document document) {
        return document.getTenantId() + "/" + document.getId() + "." + getExtension(document.getContentType());
    }

    private String getExtension(String contentType) {
        if (contentType == null) return "bin";
        return switch (contentType) {
            case "application/pdf" -> "pdf";
            case "application/msword" -> "doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx";
            case "text/plain" -> "txt";
            case "text/html" -> "html";
            case "application/json" -> "json";
            case "text/csv" -> "csv";
            default -> "bin";
        };
    }

    @Override
    public Optional<Document> findById(String id) {
        // MinIO is for binary storage, not document metadata lookup
        return Optional.empty();
    }

    @Override
    public Optional<Document> findByIdAndTenant(String id, String tenantId) {
        return Optional.empty();
    }

    @Override
    public List<Document> findByTenantId(String tenantId, int page, int size) {
        return Collections.emptyList();
    }

    @Override
    public boolean exists(String id) {
        try {
            // Check if any object exists for this document ID
            minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(bucketName + "/" + id)
                            .build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void delete(String id) {
        deleteFile(id);
    }

    @Override
    public void deleteByTenantId(String tenantId) {
        log.info("Deleting all objects for tenant from MinIO: {}", tenantId);
        // In production, would list and delete all objects with tenantId prefix
    }

    @Override
    public long count() {
        return 0;
    }

    @Override
    public long countByTenantId(String tenantId) {
        return 0;
    }

    @Override
    public boolean healthCheck() {
        try {
            return minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucketName).build());
        } catch (Exception e) {
            log.error("MinIO health check failed", e);
            return false;
        }
    }
}
