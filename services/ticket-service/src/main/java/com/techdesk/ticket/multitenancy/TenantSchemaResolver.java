package com.techdesk.ticket.multitenancy;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Hibernate SPI — called on every session open to determine which schema this session should target
@Component
public class TenantSchemaResolver implements CurrentTenantIdentifierResolver<String> {

    private static final Logger log = LoggerFactory.getLogger(TenantSchemaResolver.class);

    @Override
    public String resolveCurrentTenantIdentifier() {
        TenantContext.TenantInfo info = TenantContext.get();
        if (info == null) {
            // P1 fix: returning "public" here crashes TenantConnectionProvider (regex rejects it).
            // Throw instead so the request fails fast with a clear error, not a cryptic SQL exception.
            log.error("TenantContext is empty — rejecting request with no tenant identifier");
            throw new TenantIsolationException("NONE", "NO_CONTEXT");
        }
        return info.schemaName();
    }

    // Prevents Hibernate from reusing a stale session if tenant switches mid-thread (safety net)
    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
