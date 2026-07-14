package com.techdesk.asset.asset.repository;

import com.techdesk.asset.asset.entity.Asset;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Asset repository excluding soft-deleted rows by default.
public interface AssetRepository extends JpaRepository<Asset, UUID> {

    // Duplicate-tag guard spanning all rows including soft-deleted ones.
    boolean existsByAssetTag(String assetTag);

    // Fetches a live asset by id.
    Optional<Asset> findByIdAndDeletedAtIsNull(UUID id);

    // Paginated, filtered listing excluding soft-deleted rows.
    @Query("""
            SELECT a FROM Asset a
            WHERE a.deletedAt IS NULL
              AND (:status   IS NULL OR a.status   = :status)
              AND (:category IS NULL OR a.category = :category)
            ORDER BY a.createdAt DESC
            """)
    Page<Asset> search(@Param("status") String status,
                       @Param("category") String category,
                       Pageable pageable);

    // Assets currently assigned to a given employee.
    List<Asset> findByAssignedToAndDeletedAtIsNull(UUID assignedTo);

    // Live assets whose warranty falls within the alert window.
    @Query("""
            SELECT a FROM Asset a
            WHERE a.deletedAt IS NULL
              AND a.warrantyExpiry IS NOT NULL
              AND a.warrantyExpiry BETWEEN :today AND :cutoff
            """)
    List<Asset> findExpiringWarranties(@Param("today") LocalDate today,
                                       @Param("cutoff") LocalDate cutoff);

    // Internal availability check for the first AVAILABLE asset in a category.
    Optional<Asset> findFirstByCategoryAndStatusAndDeletedAtIsNull(String category, String status);
}
