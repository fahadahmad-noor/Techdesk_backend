package com.techdesk.common.multitenancy;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Hibernate SPI — resolves the current tenant schema from TenantContext
@Component
public class TenantSchemaResolver implements CurrentTenantIdentifierResolver<String> {

    private static final Logger log = LoggerFactory.getLogger(TenantSchemaResolver.class);

    // Falls back to "public" when no request is in flight (e.g. framework bootstrap
    // opening a session to build the JPA repository factory). This is safe: no real
    // query runs against that session, and TenantIsolationGuard (a StatementInspector)
    // is the actual enforcement point that blocks any SQL executed without a
    // TenantContext, so real requests can never leak across schemas.
    @Override
    public String resolveCurrentTenantIdentifier() {
        TenantContext.TenantInfo info = TenantContext.get();
        if (info == null) {
            log.debug("TenantContext is empty — falling back to default schema (bootstrap/no request)");
            return "public";
        }
        return info.schemaName();
    }

    // Prevents Hibernate from reusing a stale session if tenant switches mid-thread
    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
