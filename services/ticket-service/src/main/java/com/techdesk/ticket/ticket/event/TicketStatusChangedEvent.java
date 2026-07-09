package com.techdesk.ticket.ticket.event;

import org.springframework.context.ApplicationEvent;

import java.util.UUID;

/** Published whenever a ticket's status changes successfully. */
public class TicketStatusChangedEvent extends ApplicationEvent {

    private final UUID ticketId;
    private final String previousStatus;
    private final String newStatus;
    private final UUID actorId;
    private final String actorRole;

    public TicketStatusChangedEvent(Object source, UUID ticketId,
                                    String previousStatus, String newStatus,
                                    UUID actorId, String actorRole) {
        super(source);
        this.ticketId       = ticketId;
        this.previousStatus = previousStatus;
        this.newStatus      = newStatus;
        this.actorId        = actorId;
        this.actorRole      = actorRole;
    }

    public UUID getTicketId()        { return ticketId; }
    public String getPreviousStatus(){ return previousStatus; }
    public String getNewStatus()     { return newStatus; }
    public UUID getActorId()         { return actorId; }
    public String getActorRole()     { return actorRole; }
}
