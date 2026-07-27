package com.techdesk.sla.scheduler;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * SLA scan queries against the tenant {@code tickets} table. Schema-routed by Hibernate
 * multi-tenancy, so the active TenantContext (set by the scheduler per tenant) scopes every row.
 * "Open" excludes terminal states: RESOLVED, CLOSED, CANCELLED.
 */
public interface TicketSlaRepository extends JpaRepository<TicketSlaView, UUID> {

    // Candidates for an SLA_WARNING: not yet breached, not yet warned, still open, has a deadline.
    @Query("""
            SELECT t FROM TicketSlaView t
            WHERE t.slaBreached = false
              AND t.slaWarningSent = false
              AND t.status NOT IN ('RESOLVED', 'CLOSED', 'CANCELLED')
              AND t.slaDueAt IS NOT NULL
            """)
    List<TicketSlaView> findTicketsNeedingWarningCheck();

    // Candidates for a breach: not yet flagged, still open, deadline already in the past.
    @Query("""
            SELECT t FROM TicketSlaView t
            WHERE t.slaBreached = false
              AND t.status NOT IN ('RESOLVED', 'CLOSED', 'CANCELLED')
              AND t.slaDueAt IS NOT NULL
              AND t.slaDueAt < :now
            """)
    List<TicketSlaView> findTicketsBreached(@Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE TicketSlaView t SET t.slaWarningSent = true WHERE t.id = :id")
    void markWarningSent(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE TicketSlaView t SET t.slaBreached = true WHERE t.id = :id")
    void markBreached(@Param("id") UUID id);
}
