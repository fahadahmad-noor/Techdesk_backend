package com.techdesk.asset.asset.repository;

import com.techdesk.asset.asset.entity.AssetAssignmentHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssetAssignmentHistoryRepository
        extends JpaRepository<AssetAssignmentHistory, UUID> {

    /** The currently-open assignment for an asset (used to identify the current holder). */
    Optional<AssetAssignmentHistory> findByAssetIdAndReturnedAtIsNull(UUID assetId);

    /** Full assignment history for an asset, newest first. */
    List<AssetAssignmentHistory> findByAssetIdOrderByAssignedAtDesc(UUID assetId);
}
