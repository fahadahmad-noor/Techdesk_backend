package com.techdesk.asset.asset.repository;

import com.techdesk.asset.asset.entity.Asset;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    // Row-locking variant used by assign()/unassign() to close the TOCTOU race where two
    // concurrent requests could both read status=AVAILABLE before either commits. Combined
    // with @Version on Asset for defense in depth.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Asset a WHERE a.id = :id AND a.deletedAt IS NULL")
    Optional<Asset> findByIdAndDeletedAtIsNullForUpdate(@Param("id") UUID id);

    // Paginated, filtered listing excluding soft-deleted rows. `search` matches name or asset
    // tag, case-insensitively, as a substring (e.g. "dell" matches "Dell Latitude" and "AST-DELL-1").
    // `cast(:search as string)` is required — with a bare `:search`, Postgres can't infer a
    // parameter type from a null value (the normal case: no search term entered yet) and binds
    // it as bytea by default, so `LOWER(bytea)` fails with "function lower(bytea) does not
    // exist" on every single call, search or not. This was breaking the whole asset list.
    @Query("""
            SELECT a FROM Asset a
            WHERE a.deletedAt IS NULL
              AND (:status   IS NULL OR a.status   = :status)
              AND (:category IS NULL OR a.category = :category)
              AND (cast(:search as string) IS NULL
                   OR LOWER(a.name)     LIKE LOWER(CONCAT('%', cast(:search as string), '%'))
                   OR LOWER(a.assetTag) LIKE LOWER(CONCAT('%', cast(:search as string), '%')))
            ORDER BY a.createdAt DESC
            """)
    Page<Asset> search(@Param("status") String status,
                       @Param("category") String category,
                       @Param("search") String search,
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
