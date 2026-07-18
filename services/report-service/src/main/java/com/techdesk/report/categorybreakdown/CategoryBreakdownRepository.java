package com.techdesk.report.categorybreakdown;

import com.techdesk.report.common.entity.ReportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface CategoryBreakdownRepository extends JpaRepository<ReportTicket, UUID> {

    // Ticket volume per category within the range. [categoryId, count]
    @Query("""
            SELECT t.categoryId, COUNT(t) FROM ReportTicket t
            WHERE t.createdAt BETWEEN :from AND :to AND t.categoryId IS NOT NULL
            GROUP BY t.categoryId
            """)
    List<Object[]> countByCategory(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
