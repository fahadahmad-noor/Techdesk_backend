package com.techdesk.report.staffperformance;

import com.techdesk.report.common.entity.ReportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface StaffPerformanceRepository extends JpaRepository<ReportTicket, UUID> {

    /**
     * Per-staff performance aggregates within the range. Postgres-specific (EXTRACT/EPOCH,
     * INTERVAL, boolean); unit tests mock this repository. response* counts LEFT JOIN the
     * matching sla_policy so response-SLA compliance can be measured where a policy exists.
     */
    @Query(value = """
            SELECT cast(t.assigned_to AS text) AS staffId,
                   SUM(CASE WHEN t.status IN ('RESOLVED','CLOSED') THEN 1 ELSE 0 END) AS resolvedCount,
                   AVG(CASE WHEN t.resolved_at IS NOT NULL
                            THEN EXTRACT(EPOCH FROM (t.resolved_at - t.created_at)) END) AS avgResolutionSeconds,
                   SUM(CASE WHEN t.status IN ('RESOLVED','CLOSED') AND t.is_sla_breached = false
                            THEN 1 ELSE 0 END) AS compliantResolvedCount,
                   SUM(CASE WHEN t.first_response_at IS NOT NULL AND p.response_time_hours IS NOT NULL
                            AND t.first_response_at <= t.created_at + (p.response_time_hours * INTERVAL '1 hour')
                            THEN 1 ELSE 0 END) AS responseCompliantCount,
                   SUM(CASE WHEN t.first_response_at IS NOT NULL AND p.response_time_hours IS NOT NULL
                            THEN 1 ELSE 0 END) AS responseEligibleCount
            FROM tickets t
            LEFT JOIN sla_policies p ON p.category_id = t.category_id AND p.priority = t.priority
            WHERE t.assigned_to IS NOT NULL AND t.created_at BETWEEN :from AND :to
            GROUP BY t.assigned_to
            """, nativeQuery = true)
    List<StaffPerformanceProjection> aggregate(@Param("from") LocalDateTime from,
                                               @Param("to") LocalDateTime to);
}
