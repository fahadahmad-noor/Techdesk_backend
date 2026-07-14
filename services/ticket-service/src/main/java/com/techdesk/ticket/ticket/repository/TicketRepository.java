package com.techdesk.ticket.ticket.repository;

import com.techdesk.ticket.ticket.entity.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/** Ticket repository. */
public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    /** Returns tickets visible to a specific reporter (EMPLOYEE view). */
    @Query("""
            SELECT t FROM Ticket t
            WHERE t.reporterId = :reporterId
              AND (:status   IS NULL OR t.status   = :status)
              AND (:priority IS NULL OR t.priority = :priority)
            ORDER BY t.createdAt DESC
            """)
    Page<Ticket> findByReporter(@Param("reporterId") UUID reporterId,
                                @Param("status")     String status,
                                @Param("priority")   String priority,
                                Pageable pageable);

    /** Returns all tickets across the tenant (IT_STAFF / IT_MANAGER view). */
    @Query("""
            SELECT t FROM Ticket t
            WHERE (:status     IS NULL OR t.status     = :status)
              AND (:priority   IS NULL OR t.priority   = :priority)
              AND (:categoryId IS NULL OR t.category.id = :categoryId)
              AND (:assignedTo IS NULL OR t.assignedTo = :assignedTo)
            ORDER BY t.createdAt DESC
            """)
    Page<Ticket> findAllFiltered(@Param("status")     String status,
                                 @Param("priority")   String priority,
                                 @Param("categoryId") UUID categoryId,
                                 @Param("assignedTo") UUID assignedTo,
                                 Pageable pageable);
}
