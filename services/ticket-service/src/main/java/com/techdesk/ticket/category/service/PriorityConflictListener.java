package com.techdesk.ticket.category.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Listens for {@link PriorityConflictEvent} and writes a structured WARN log.
 *
 * <p>In Phase 4.3, when the {@code audit_logs} table and listener are available,
 * this class will also persist the conflict to the DB — zero changes to the engine.
 */
@Component
public class PriorityConflictListener {

    private static final Logger log = LoggerFactory.getLogger(PriorityConflictListener.class);

    @EventListener
    public void onConflict(PriorityConflictEvent event) {
        log.warn("[PriorityConflict] Ambiguous priority detected | categoryId={} | scores={} | matchedRules={} | descriptionSnippet={}",
                event.getCategoryId(),
                event.getScoreBuckets(),
                event.getMatchedRuleIds(),
                event.getTicketDescriptionSnippet());
    }
}
