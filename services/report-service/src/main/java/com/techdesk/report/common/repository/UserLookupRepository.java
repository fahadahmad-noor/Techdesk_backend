package com.techdesk.report.common.repository;

import com.techdesk.report.common.entity.ReportUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Shared read-only lookup of user names for reports that group by staff member. */
public interface UserLookupRepository extends JpaRepository<ReportUser, UUID> {
}
