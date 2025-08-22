package com.searchflow.common.storage;

import com.searchflow.common.model.Document;

import java.util.List;
import java.util.Optional;

public interface StorageProvider {

    StorageType getType();

    String getProviderName();

    Document save(Document document);

    Optional<Document> findById(String id);

    Optional<Document> findByIdAndTenant(String id, String tenantId);

    List<Document> findByTenantId(String tenantId, int page, int size);

    boolean exists(String id);

    void delete(String id);

    void deleteByTenantId(String tenantId);

    long count();

    long countByTenantId(String tenantId);

    boolean healthCheck();

    default boolean supports(StorageType type) {
        return getType() == type;
    }
}
