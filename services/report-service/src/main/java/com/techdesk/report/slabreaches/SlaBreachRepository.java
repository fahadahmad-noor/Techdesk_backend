package com.techdesk.report.slabreaches;

import com.techdesk.report.common.entity.ReportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface SlaBreachRepository extends JpaRepository<ReportTicket, UUID> {

    // Breach counts grouped by category. [categoryId, count]
    @Query("""
            SELECT t.categoryId, COUNT(t) FROM ReportTicket t
            WHERE t.slaBreached = true AND t.createdAt BETWEEN :from AND :to
              AND t.categoryId IS NOT NULL
            GROUP BY t.categoryId
            """)
    List<Object[]> breachesByCategory(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // Breach counts grouped by assigned staff. [staffId, count]
    @Query("""
            SELECT t.assignedTo, COUNT(t) FROM ReportTicket t
            WHERE t.slaBreached = true AND t.createdAt BETWEEN :from AND :to
              AND t.assignedTo IS NOT NULL
            GROUP BY t.assignedTo
            """)
    List<Object[]> breachesByStaff(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // Breach counts grouped by calendar day. [period(yyyy-MM-dd), count]  (Postgres-specific)
    @Query(value = """
            SELECT to_char(date_trunc('day', created_at), 'YYYY-MM-DD') AS period, COUNT(*) AS cnt
            FROM tickets
            WHERE is_sla_breached = true AND created_at BETWEEN :from AND :to
            GROUP BY date_trunc('day', created_at)
            ORDER BY date_trunc('day', created_at)
            """, nativeQuery = true)
    List<Object[]> breachesByDay(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
