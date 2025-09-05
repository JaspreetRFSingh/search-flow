package com.searchflow.storage.repository;

import com.searchflow.storage.entity.DocumentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    Optional<DocumentEntity> findByIdAndTenantId(UUID id, String tenantId);

    Optional<DocumentEntity> findByChecksum(String checksum);

    boolean existsByChecksum(String checksum);

    Page<DocumentEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<DocumentEntity> findByTenantIdAndStatus(String tenantId, DocumentEntity.DocumentStatus status, Pageable pageable);

    List<DocumentEntity> findByTenantIdAndStatusIn(String tenantId, List<DocumentEntity.DocumentStatus> statuses);

    @Query("SELECT d FROM DocumentEntity d WHERE d.tenantId = :tenantId " +
            "AND (:status IS NULL OR d.status = :status) " +
            "AND d.createdAt BETWEEN :from AND :to")
    Page<DocumentEntity> findByTenantIdAndStatusAndDateRange(
            @Param("tenantId") String tenantId,
            @Param("status") DocumentEntity.DocumentStatus status,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);

    @Query("SELECT d FROM DocumentEntity d WHERE d.tenantId = :tenantId " +
            "AND (LOWER(d.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(d.content) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<DocumentEntity> searchByKeyword(
            @Param("tenantId") String tenantId,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query("SELECT COUNT(d) FROM DocumentEntity d WHERE d.tenantId = :tenantId")
    long countByTenantId(@Param("tenantId") String tenantId);

    @Query("SELECT d.status, COUNT(d) FROM DocumentEntity d WHERE d.tenantId = :tenantId GROUP BY d.status")
    List<Object[]> countByStatusGrouped(@Param("tenantId") String tenantId);

    @Modifying
    @Query("UPDATE DocumentEntity d SET d.status = :status WHERE d.id = :id AND d.tenantId = :tenantId")
    int updateStatus(@Param("id") UUID id, @Param("tenantId") String tenantId,
                     @Param("status") DocumentEntity.DocumentStatus status);

    @Modifying
    @Query("UPDATE DocumentEntity d SET d.status = :status, d.indexedAt = :indexedAt WHERE d.id = :id")
    int markIndexed(@Param("id") UUID id, @Param("status") DocumentEntity.DocumentStatus status,
                    @Param("indexedAt") Instant indexedAt);

    @Modifying
    @Query("UPDATE DocumentEntity d SET d.status = 'DELETED' WHERE d.tenantId = :tenantId")
    int softDeleteByTenantId(@Param("tenantId") String tenantId);

    @Query("SELECT d FROM DocumentEntity d WHERE d.status = 'PENDING' ORDER BY d.createdAt ASC")
    List<DocumentEntity> findPendingDocuments(Pageable pageable);

    @Query("SELECT d FROM DocumentEntity d WHERE d.status = 'FAILED' AND d.updatedAt < :before")
    List<DocumentEntity> findStaleFailedDocuments(@Param("before") Instant before);
}
