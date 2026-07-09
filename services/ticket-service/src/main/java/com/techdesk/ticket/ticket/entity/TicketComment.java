package com.techdesk.ticket.ticket.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Maps the existing {@code ticket_comments} table (V5 migration). */
@Entity
@Table(name = "ticket_comments")
public class TicketComment {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    /** UUID of the commenter */
    @Column(name = "author_id")
    private UUID authorId;

    @Column(name = "comment_text", nullable = false, columnDefinition = "TEXT")
    private String commentText;

    /** Internal notes are shown only to IT staff / managers */
    @Column(name = "is_internal", nullable = false)
    private boolean isInternal;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** JPA requires a no-arg constructor. */
    protected TicketComment() {}

    public TicketComment(UUID id, Ticket ticket, UUID authorId,
                         String commentText, boolean isInternal) {
        this.id          = id;
        this.ticket      = ticket;
        this.authorId    = authorId;
        this.commentText = commentText;
        this.isInternal  = isInternal;
        this.createdAt   = LocalDateTime.now();
    }

    public UUID getId()              { return id; }
    public Ticket getTicket()        { return ticket; }
    public UUID getAuthorId()        { return authorId; }
    public String getCommentText()   { return commentText; }
    public boolean isInternal()      { return isInternal; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
