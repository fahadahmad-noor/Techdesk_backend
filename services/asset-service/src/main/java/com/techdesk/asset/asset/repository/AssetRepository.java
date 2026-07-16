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

/** Asset repository — all reads exclude soft-deleted rows unless stated otherwise. */
public interface AssetRepository extends JpaRepository<Asset, UUID> {

    /**
     * Duplicate-tag guard. Deliberately ignores {@code deletedAt}: {@code asset_tag} is a
     * physical serial number with a DB-level UNIQUE constraint spanning all rows (including
     * soft-deleted), so the app-level check must match that scope to avoid a save-time
     * constraint violation being surfaced as a 500.
     */
    boolean existsByAssetTag(String assetTag);

    /** Fetches a live asset by id (soft-deleted rows are treated as absent). */
    Optional<Asset> findByIdAndDeletedAtIsNull(UUID id);

    /** Paginated, filtered listing (status/category optional), excluding soft-deleted rows. */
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

    /** Assets currently assigned to a given employee (EMPLOYEE "My Assets" view). */
    List<Asset> findByAssignedToAndDeletedAtIsNull(UUID assignedTo);

    /** Warranty-expiry job: live assets whose warranty falls within the alert window. */
    @Query("""
            SELECT a FROM Asset a
            WHERE a.deletedAt IS NULL
              AND a.warrantyExpiry IS NOT NULL
              AND a.warrantyExpiry BETWEEN :today AND :cutoff
            """)
    List<Asset> findExpiringWarranties(@Param("today") LocalDate today,
                                       @Param("cutoff") LocalDate cutoff);

    /** Internal availability check for gadget-service: first AVAILABLE asset in a category. */
    Optional<Asset> findFirstByCategoryAndStatusAndDeletedAtIsNull(String category, String status);
}
