package com.searchflow.common.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Getter
public class Document {

    private String id;
    private String tenantId;
    private String title;
    private String content;
    private String contentType;
    private Long fileSize;
    private String checksum;
    private DocumentStatus status;
    private Integer version;
    private Map<String, String> metadata;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant indexedAt;

    public Document() {
        this.id = UUID.randomUUID().toString();
        this.version = 1;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.status = DocumentStatus.PENDING;
    }

    @JsonCreator
    public Document(String id, String tenantId, String title, String content,
                    String contentType, Long fileSize, String checksum,
                    DocumentStatus status, Integer version,
                    Map<String, String> metadata, Instant createdAt,
                    Instant updatedAt, Instant indexedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.title = title;
        this.content = content;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.checksum = checksum;
        this.status = status;
        this.version = version;
        this.metadata = metadata;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.indexedAt = indexedAt;
    }

    public void markProcessing() {
        this.status = DocumentStatus.PROCESSING;
        this.updatedAt = Instant.now();
    }

    public void markIndexed() {
        this.status = DocumentStatus.INDEXED;
        this.indexedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public void markFailed() {
        this.status = DocumentStatus.FAILED;
        this.updatedAt = Instant.now();
    }

    public void markDeleted() {
        this.status = DocumentStatus.DELETED;
        this.updatedAt = Instant.now();
    }

    public void incrementVersion() {
        this.version++;
        this.updatedAt = Instant.now();
    }

    @Getter
    @AllArgsConstructor
    public enum DocumentStatus {
        PENDING("pending"),
        PROCESSING("processing"),
        INDEXED("indexed"),
        FAILED("failed"),
        DELETED("deleted");

        private final String value;

        @JsonValue
        public String getValue() {
            return value;
        }

        public static DocumentStatus fromValue(String value) {
            for (DocumentStatus status : values()) {
                if (status.value.equalsIgnoreCase(value)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("Unknown DocumentStatus: " + value);
        }
    }
}
