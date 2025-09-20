package com.searchflow.storage.controller;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.storage.provider.postgres.PostgresStorageProvider;
import com.searchflow.storage.provider.redis.RedisStorageProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final PostgresStorageProvider postgresStorageProvider;
    private final RedisStorageProvider redisStorageProvider;

    @PostMapping
    public ResponseEntity<Document> createDocument(@Valid @RequestBody Document document) {
        log.info("Creating document: tenantId={}, title={}", document.getTenantId(), document.getTitle());

        Document saved = postgresStorageProvider.save(document);
        redisStorageProvider.save(saved); // Cache in Redis

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Document> getDocument(@PathVariable String id,
                                                 @RequestParam String tenantId) {
        log.debug("Getting document: id={}, tenantId={}", id, tenantId);

        // Try Redis cache first
        var cachedDoc = redisStorageProvider.findById(id);
        if (cachedDoc.isPresent() && cachedDoc.get().getTenantId().equals(tenantId)) {
            log.debug("Document found in Redis cache: id={}", id);
            return ResponseEntity.ok(cachedDoc.get());
        }

        // Fall back to PostgreSQL
        return postgresStorageProvider.findByIdAndTenant(id, tenantId)
                .map(doc -> {
                    redisStorageProvider.save(doc); // Update cache
                    return ResponseEntity.ok(doc);
                })
                .orElseThrow(() -> new SearchFlowException(
                        SearchFlowException.ErrorCode.DOCUMENT_NOT_FOUND,
                        "Document not found: " + id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Document> updateDocument(@PathVariable String id,
                                                    @RequestParam String tenantId,
                                                    @Valid @RequestBody Document document) {
        log.info("Updating document: id={}, tenantId={}", id, tenantId);

        Document existing = postgresStorageProvider.findByIdAndTenant(id, tenantId)
                .orElseThrow(() -> new SearchFlowException(
                        SearchFlowException.ErrorCode.DOCUMENT_NOT_FOUND,
                        "Document not found for update: " + id));

        document.setId(id);
        document.setTenantId(tenantId);
        document.incrementVersion();

        Document updated = postgresStorageProvider.save(document);
        redisStorageProvider.save(updated); // Update cache

        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(@PathVariable String id,
                                                @RequestParam String tenantId) {
        log.info("Deleting document: id={}, tenantId={}", id, tenantId);

        postgresStorageProvider.findByIdAndTenant(id, tenantId)
                .orElseThrow(() -> new SearchFlowException(
                        SearchFlowException.ErrorCode.DOCUMENT_NOT_FOUND,
                        "Document not found for deletion: " + id));

        postgresStorageProvider.delete(id);
        redisStorageProvider.delete(id); // Remove from cache

        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<Page<Document>> listDocuments(
            @RequestParam String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {

        log.debug("Listing documents: tenantId={}, page={}, size={}, status={}",
                tenantId, page, size, status);

        Pageable pageable = PageRequest.of(page, size);
        List<Document> documents;
        long total;

        if (status != null) {
            documents = postgresStorageProvider.findByTenantId(tenantId, page, size);
            total = postgresStorageProvider.countByTenantId(tenantId);
        } else {
            documents = postgresStorageProvider.findByTenantId(tenantId, page, size);
            total = postgresStorageProvider.countByTenantId(tenantId);
        }

        return ResponseEntity.ok(new PageImpl<>(documents, pageable, total));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        boolean postgresHealthy = postgresStorageProvider.healthCheck();
        boolean redisHealthy = redisStorageProvider.healthCheck();

        Map<String, Object> health = Map.of(
                "status", (postgresHealthy && redisHealthy) ? "UP" : "DOWN",
                "postgres", postgresHealthy ? "UP" : "DOWN",
                "redis", redisHealthy ? "UP" : "DOWN"
        );

        HttpStatus status = (postgresHealthy && redisHealthy) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(health);
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats(@RequestParam String tenantId) {
        long total = postgresStorageProvider.countByTenantId(tenantId);
        long cached = redisStorageProvider.countByTenantId(tenantId);

        Map<String, Object> stats = Map.of(
                "tenantId", tenantId,
                "totalDocuments", total,
                "cachedDocuments", cached
        );

        return ResponseEntity.ok(stats);
    }
}
