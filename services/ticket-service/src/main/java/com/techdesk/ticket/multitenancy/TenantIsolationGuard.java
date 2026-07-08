package com.techdesk.ticket.multitenancy;

import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Last line of defence — validates TenantContext is set before ANY SQL runs, and blocks cross-schema SQL references
@Component
public class TenantIsolationGuard implements StatementInspector {

    private static final Logger log = LoggerFactory.getLogger(TenantIsolationGuard.class);

    // Matches any explicit schema reference like "tenant_ats." in raw SQL
    private static final Pattern SCHEMA_REF = Pattern.compile("\\b(tenant_[a-z0-9_]+)\\.");

    @Override
    public String inspect(String sql) {
        TenantContext.TenantInfo info = TenantContext.get();

        // P2 fix: With SCHEMA multi-tenancy, Hibernate relies on search_path and most SQL has
        // NO explicit schema prefix. The critical guard is ensuring TenantContext is populated,
        // which proves TenantConnectionProvider has already set the correct search_path.
        if (info == null) {
            log.error("ISOLATION BREACH — SQL executed with no active TenantContext | sql={}", sql);
            throw new TenantIsolationException("NONE", "NO_CONTEXT");
        }

        // Secondary guard: if the SQL DOES contain an explicit schema reference, verify it matches
        Matcher m = SCHEMA_REF.matcher(sql);
        while (m.find()) {
            String found = m.group(1);
            if (!found.equals(info.schemaName())) {
                log.error("ISOLATION BREACH — expected schema [{}] but SQL references [{}] | sql={}",
                        info.schemaName(), found, sql);
                throw new TenantIsolationException(info.schemaName(), found);
            }
        }

        return sql;
    }
}
