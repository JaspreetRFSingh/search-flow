package com.searchflow.storage.provider.postgres;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.common.storage.StorageProvider;
import com.searchflow.common.storage.StorageType;
import com.searchflow.storage.entity.DocumentEntity;
import com.searchflow.storage.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class PostgresStorageProvider implements StorageProvider {

    private final DocumentRepository documentRepository;

    @Override
    public StorageType getType() {
        return StorageType.RELATIONAL;
    }

    @Override
    public String getProviderName() {
        return "postgresql";
    }

    @Override
    public Document save(Document document) {
        log.debug("Saving document to PostgreSQL: id={}", document.getId());

        DocumentEntity entity = toEntity(document);
        DocumentEntity saved = documentRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Document> findById(String id) {
        log.debug("Finding document by ID: {}", id);
        return documentRepository.findById(UUID.fromString(id))
                .map(this::toDomain);
    }

    @Override
    public Optional<Document> findByIdAndTenant(String id, String tenantId) {
        log.debug("Finding document by ID and tenant: id={}, tenant={}", id, tenantId);
        return documentRepository.findByIdAndTenantId(UUID.fromString(id), tenantId)
                .map(this::toDomain);
    }

    @Override
    public List<Document> findByTenantId(String tenantId, int page, int size) {
        log.debug("Finding documents for tenant: {}, page={}, size={}", tenantId, page, size);
        return documentRepository.findByTenantId(tenantId, PageRequest.of(page, size))
                .getContent()
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public boolean exists(String id) {
        return documentRepository.existsById(UUID.fromString(id));
    }

    @Override
    public void delete(String id) {
        log.debug("Deleting document: id={}", id);
        if (!documentRepository.existsById(UUID.fromString(id))) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.DOCUMENT_NOT_FOUND,
                    "Document not found: " + id);
        }
        documentRepository.deleteById(UUID.fromString(id));
    }

    @Override
    public void deleteByTenantId(String tenantId) {
        log.info("Soft deleting all documents for tenant: {}", tenantId);
        documentRepository.softDeleteByTenantId(tenantId);
    }

    @Override
    public long count() {
        return documentRepository.count();
    }

    @Override
    public long countByTenantId(String tenantId) {
        return documentRepository.countByTenantId(tenantId);
    }

    @Override
    public boolean healthCheck() {
        try {
            documentRepository.count();
            return true;
        } catch (Exception e) {
            log.error("PostgreSQL health check failed", e);
            return false;
        }
    }

    private DocumentEntity toEntity(Document document) {
        return DocumentEntity.builder()
                .id(document.getId() != null ? UUID.fromString(document.getId()) : null)
                .tenantId(document.getTenantId())
                .title(document.getTitle())
                .content(document.getContent())
                .contentType(document.getContentType())
                .fileSize(document.getFileSize())
                .checksum(document.getChecksum())
                .status(DocumentEntity.DocumentStatus.valueOf(document.getStatus().name()))
                .version(document.getVersion())
                .metadata(document.getMetadata())
                .createdAt(document.getCreatedAt())
                .updatedAt(document.getUpdatedAt())
                .indexedAt(document.getIndexedAt())
                .build();
    }

    private Document toDomain(DocumentEntity entity) {
        Document document = new Document(
                entity.getId().toString(),
                entity.getTenantId(),
                entity.getTitle(),
                entity.getContent(),
                entity.getContentType(),
                entity.getFileSize(),
                entity.getChecksum(),
                Document.DocumentStatus.valueOf(entity.getStatus().name()),
                entity.getVersion(),
                entity.getMetadata(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getIndexedAt()
        );
        return document;
    }
}
