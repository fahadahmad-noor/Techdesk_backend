package com.techdesk.ticket.ticket.exception;

/** Thrown when an EMPLOYEE caller attempts to post an internal comment (isInternal=true). */
public class InternalCommentForbiddenException extends RuntimeException {

    public InternalCommentForbiddenException() {
        super("Employees are not permitted to post internal notes");
    }
}
