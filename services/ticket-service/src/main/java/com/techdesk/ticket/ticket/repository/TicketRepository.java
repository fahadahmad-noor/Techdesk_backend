package com.techdesk.ticket.ticket.repository;

import com.techdesk.ticket.ticket.entity.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.UUID;

/** Ticket repository. */
public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    /** Current open workload for a staff member — used by the auto-assignment engine's availabilityScore/workloadPenalty. */
    @Query("""
            SELECT COUNT(t) FROM Ticket t
            WHERE t.assignedTo = :staffId
              AND t.status IN :activeStatuses
            """)
    long countActiveByAssignedTo(@Param("staffId") UUID staffId,
                                 @Param("activeStatuses") Collection<String> activeStatuses);

    /**
     * Whether this staff member has previously resolved a ticket AT THIS PRIORITY LEVEL — priorityExperience.
     * Distinct from skillMatch (which already covers category/skill relevance): this measures a track
     * record handling tickets under the same urgency, e.g. proven reliability on CRITICAL incidents.
     */
    @Query("""
            SELECT COUNT(t) FROM Ticket t
            WHERE t.assignedTo = :staffId
              AND t.priority = :priority
              AND t.status IN :resolvedStatuses
            """)
    long countResolvedByAssignedToAndPriority(@Param("staffId") UUID staffId,
                                              @Param("priority") String priority,
                                              @Param("resolvedStatuses") Collection<String> resolvedStatuses);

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
