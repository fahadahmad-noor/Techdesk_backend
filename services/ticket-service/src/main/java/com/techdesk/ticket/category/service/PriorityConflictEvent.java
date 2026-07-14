package com.techdesk.ticket.category.service;

import org.springframework.context.ApplicationEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Published by {@link PriorityEngine} when two priority buckets have scores
 * within the configured conflict threshold — indicating an ambiguous rule match.
 *
 * <p>A {@code @EventListener} logs this synchronously. In Phase 4.3 the same
 * event will also persist a record to {@code audit_logs} without any rework here.
 */
public class PriorityConflictEvent extends ApplicationEvent {

    private final UUID categoryId;
    private final Map<String, Integer> scoreBuckets;
    private final List<UUID> matchedRuleIds;
    private final String ticketDescriptionSnippet;

    public PriorityConflictEvent(Object source,
                                 UUID categoryId,
                                 Map<String, Integer> scoreBuckets,
                                 List<UUID> matchedRuleIds,
                                 String ticketDescriptionSnippet) {
        super(source);
        this.categoryId = categoryId;
        this.scoreBuckets = scoreBuckets;
        this.matchedRuleIds = matchedRuleIds;
        // Truncate to avoid storing large blobs in event objects
        this.ticketDescriptionSnippet = ticketDescriptionSnippet != null
                && ticketDescriptionSnippet.length() > 200
                ? ticketDescriptionSnippet.substring(0, 200)
                : ticketDescriptionSnippet;
    }

    public UUID getCategoryId()                  { return categoryId; }
    public Map<String, Integer> getScoreBuckets(){ return scoreBuckets; }
    public List<UUID> getMatchedRuleIds()        { return matchedRuleIds; }
    public String getTicketDescriptionSnippet()  { return ticketDescriptionSnippet; }
}
