package com.searchflow.storage.provider.mongodb;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MongoDocumentRepository extends MongoRepository<MongoDocument, String> {

    Optional<MongoDocument> findByIdAndTenantId(String id, String tenantId);

    Optional<MongoDocument> findByChecksum(String checksum);

    boolean existsByChecksum(String checksum);

    Page<MongoDocument> findByTenantId(String tenantId, Pageable pageable);

    Page<MongoDocument> findByTenantIdAndStatus(String tenantId, String status, Pageable pageable);

    List<MongoDocument> findByTenantIdAndStatusIn(String tenantId, List<String> statuses);

    @Query("{'tenantId': ?0, $or: [{'title': {$regex: ?1, $options: 'i'}}, {'content': {$regex: ?1, $options: 'i'}}]}")
    Page<MongoDocument> searchByKeyword(String tenantId, String keyword, Pageable pageable);

    long countByTenantId(String tenantId);

    void deleteByTenantId(String tenantId);

    @Query("{'status': 'PENDING'}")
    List<MongoDocument> findPendingDocuments(Pageable pageable);

    @Query("{'status': 'FAILED', 'updatedAt': {$lt: ?0}}")
    List<MongoDocument> findStaleFailedDocuments(java.time.Instant before);
}
