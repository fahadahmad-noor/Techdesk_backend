package com.techdesk.report.assetutilization;

import com.techdesk.report.common.entity.ReportAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface AssetUtilizationRepository extends JpaRepository<ReportAsset, UUID> {

    // Snapshot count by status, excluding soft-deleted assets. [status, count]
    @Query("SELECT a.status, COUNT(a) FROM ReportAsset a WHERE a.deletedAt IS NULL GROUP BY a.status")
    List<Object[]> countByStatus();
}
