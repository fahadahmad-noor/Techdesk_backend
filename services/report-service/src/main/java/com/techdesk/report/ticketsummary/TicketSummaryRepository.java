package com.techdesk.report.ticketsummary;

import com.techdesk.report.common.entity.ReportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface TicketSummaryRepository extends JpaRepository<ReportTicket, UUID> {

    // Ticket counts grouped by status within the range. [status, count]
    @Query("""
            SELECT t.status, COUNT(t) FROM ReportTicket t
            WHERE t.createdAt BETWEEN :from AND :to
            GROUP BY t.status
            """)
    List<Object[]> countByStatus(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // Average resolution time in seconds over tickets resolved within the range.
    // Postgres-specific (EXTRACT/EPOCH); unit tests mock this repository.
    @Query(value = """
            SELECT AVG(EXTRACT(EPOCH FROM (resolved_at - created_at)))
            FROM tickets
            WHERE resolved_at IS NOT NULL AND created_at BETWEEN :from AND :to
            """, nativeQuery = true)
    Double avgResolutionSeconds(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
