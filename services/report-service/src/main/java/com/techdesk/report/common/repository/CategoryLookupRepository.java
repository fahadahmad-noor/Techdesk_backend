package com.techdesk.report.common.repository;

import com.techdesk.report.common.entity.ReportCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Shared read-only lookup of category names for reports that group by category. */
public interface CategoryLookupRepository extends JpaRepository<ReportCategory, UUID> {
}
