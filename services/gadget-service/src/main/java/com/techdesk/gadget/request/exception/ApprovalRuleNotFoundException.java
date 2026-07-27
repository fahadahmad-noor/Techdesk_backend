package com.techdesk.gadget.request.exception;

// Thrown when no approval rule is configured for a gadget type. Maps to HTTP 422.
public class ApprovalRuleNotFoundException extends RuntimeException {
    public ApprovalRuleNotFoundException(String gadgetType) {
        super("No approval rule configured for gadget type: " + gadgetType
                + ". A Company Admin must configure an approval rule before requests of this type can be created.");
    }
}
