package com.techdesk.sla.policy.exception;

import java.util.UUID;

public class SlaPolicyNotFoundException extends RuntimeException {
    public SlaPolicyNotFoundException(UUID id) {
        super("SLA policy not found: " + id);
    }
}
