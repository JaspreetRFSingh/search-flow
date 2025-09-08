package com.searchflow.storage.provider.mongodb;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.common.storage.StorageProvider;
import com.searchflow.common.storage.StorageType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class MongoStorageProvider implements StorageProvider {

    private final MongoDocumentRepository mongoDocumentRepository;

    @Override
    public StorageType getType() {
        return StorageType.DOCUMENT;
    }

    @Override
    public String getProviderName() {
        return "mongodb";
    }

    @Override
    public Document save(Document document) {
        log.debug("Saving document to MongoDB: id={}", document.getId());

        MongoDocument mongoDoc = toMongoDocument(document);
        MongoDocument saved = mongoDocumentRepository.save(mongoDoc);
        return toDomain(saved);
    }

    @Override
    public Optional<Document> findById(String id) {
        log.debug("Finding document by ID in MongoDB: {}", id);
        return mongoDocumentRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Document> findByIdAndTenant(String id, String tenantId) {
        log.debug("Finding document by ID and tenant in MongoDB: id={}, tenant={}", id, tenantId);
        return mongoDocumentRepository.findByIdAndTenantId(id, tenantId).map(this::toDomain);
    }

    @Override
    public List<Document> findByTenantId(String tenantId, int page, int size) {
        log.debug("Finding documents for tenant in MongoDB: {}, page={}, size={}", tenantId, page, size);
        return mongoDocumentRepository.findByTenantId(tenantId, PageRequest.of(page, size))
                .getContent()
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public boolean exists(String id) {
        return mongoDocumentRepository.existsById(id);
    }

    @Override
    public void delete(String id) {
        log.debug("Deleting document from MongoDB: id={}", id);
        if (!mongoDocumentRepository.existsById(id)) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.DOCUMENT_NOT_FOUND,
                    "Document not found in MongoDB: " + id);
        }
        mongoDocumentRepository.deleteById(id);
    }

    @Override
    public void deleteByTenantId(String tenantId) {
        log.info("Deleting all documents for tenant from MongoDB: {}", tenantId);
        mongoDocumentRepository.deleteByTenantId(tenantId);
    }

    @Override
    public long count() {
        return mongoDocumentRepository.count();
    }

    @Override
    public long countByTenantId(String tenantId) {
        return mongoDocumentRepository.countByTenantId(tenantId);
    }

    @Override
    public boolean healthCheck() {
        try {
            mongoDocumentRepository.count();
            return true;
        } catch (Exception e) {
            log.error("MongoDB health check failed", e);
            return false;
        }
    }

    private MongoDocument toMongoDocument(Document document) {
        return MongoDocument.builder()
                .id(document.getId())
                .tenantId(document.getTenantId())
                .title(document.getTitle())
                .content(document.getContent())
                .contentType(document.getContentType())
                .fileSize(document.getFileSize())
                .checksum(document.getChecksum())
                .status(document.getStatus().name())
                .version(document.getVersion())
                .metadata(document.getMetadata())
                .createdAt(document.getCreatedAt())
                .updatedAt(document.getUpdatedAt())
                .indexedAt(document.getIndexedAt())
                .build();
    }

    private Document toDomain(MongoDocument mongoDoc) {
        return new Document(
                mongoDoc.getId(),
                mongoDoc.getTenantId(),
                mongoDoc.getTitle(),
                mongoDoc.getContent(),
                mongoDoc.getContentType(),
                mongoDoc.getFileSize(),
                mongoDoc.getChecksum(),
                Document.DocumentStatus.valueOf(mongoDoc.getStatus()),
                mongoDoc.getVersion(),
                mongoDoc.getMetadata(),
                mongoDoc.getCreatedAt(),
                mongoDoc.getUpdatedAt(),
                mongoDoc.getIndexedAt()
        );
    }
}
