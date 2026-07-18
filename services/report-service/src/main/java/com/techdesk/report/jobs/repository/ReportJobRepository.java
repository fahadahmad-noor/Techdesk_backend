package com.techdesk.report.jobs.repository;

import com.techdesk.report.jobs.entity.ReportJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReportJobRepository extends JpaRepository<ReportJob, UUID> {
}
