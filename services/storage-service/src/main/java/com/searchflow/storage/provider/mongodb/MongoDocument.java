package com.searchflow.storage.provider.mongodb;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

@Document(collection = "documents")
@CompoundIndexes({
        @CompoundIndex(name = "idx_tenant_status", def = "{'tenantId': 1, 'status': 1}"),
        @CompoundIndex(name = "idx_tenant_created", def = "{'tenantId': 1, 'createdAt': -1}"),
        @CompoundIndex(name = "idx_checksum_unique", def = "{'checksum': 1}", unique = true)
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MongoDocument {

    @Id
    private String id;

    private String tenantId;
    private String title;
    private String content;
    private String contentType;
    private Long fileSize;
    private String checksum;
    private String status;
    private Integer version;
    private Map<String, String> metadata;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant indexedAt;
    private String storagePath;
}
