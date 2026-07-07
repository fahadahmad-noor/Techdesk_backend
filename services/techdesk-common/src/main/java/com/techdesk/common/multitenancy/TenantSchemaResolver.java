package com.techdesk.common.multitenancy;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Hibernate SPI — resolves the current tenant schema from TenantContext
@Component
public class TenantSchemaResolver implements CurrentTenantIdentifierResolver<String> {

    private static final Logger log = LoggerFactory.getLogger(TenantSchemaResolver.class);

    @Override
    public String resolveCurrentTenantIdentifier() {
        TenantContext.TenantInfo info = TenantContext.get();
        if (info == null) {
            log.error("TenantContext is empty — rejecting request with no tenant identifier");
            throw new TenantIsolationException("NONE", "NO_CONTEXT");
        }
        return info.schemaName();
    }

    // Prevents Hibernate from reusing a stale session if tenant switches mid-thread
    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
