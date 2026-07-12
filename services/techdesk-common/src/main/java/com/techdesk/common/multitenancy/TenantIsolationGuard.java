package com.techdesk.common.multitenancy;

import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Last line of defence — blocks cross-schema SQL references
@Component
public class TenantIsolationGuard implements StatementInspector {

    private static final Logger log = LoggerFactory.getLogger(TenantIsolationGuard.class);
    private static final Pattern SCHEMA_REF = Pattern.compile("\\b(tenant_[a-z0-9_]+)\\.");

    private final DataSource dataSource;

    public TenantIsolationGuard(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public String inspect(String sql) {
        TenantContext.TenantInfo info = TenantContext.get();

        if (info == null) {
            log.error("ISOLATION BREACH — SQL executed with no active TenantContext | sql={}", sql);
            persistBreach("NONE", "NO_CONTEXT");
            throw new TenantIsolationException("NONE", "NO_CONTEXT");
        }

        Matcher m = SCHEMA_REF.matcher(sql);
        while (m.find()) {
            String found = m.group(1);
            if (!found.equals(info.schemaName())) {
                log.error("ISOLATION BREACH — expected [{}] but SQL references [{}] | sql={}",
                        info.schemaName(), found, sql);
                persistBreach(info.schemaName(), found);
                throw new TenantIsolationException(info.schemaName(), found);
            }
        }

        return sql;
    }

    // Writes the breach to public.audit_logs using a fresh JDBC connection from the pool —
    // deliberately NOT via the current Hibernate session/EntityManager, since we're being called
    // from inside Hibernate's own statement-preparation phase and a nested flush on the same
    // session here could corrupt its action queue. A brand-new connection avoids that entirely.
    // Best-effort: a failure here must never mask the original isolation breach being thrown.
    private void persistBreach(String expectedSchema, String detectedSchema) {
        // actor_id is a UUID column — only set it when the principal actually parses as one
        // (e.g. skip "anonymousUser" for unauthenticated/no-context breaches).
        String actorId = null;
        try {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() != null) {
                String principal = auth.getPrincipal().toString();
                UUID.fromString(principal);
                actorId = principal;
            }
        } catch (Exception ignored) {
            // Not a UUID, or no security context — leave actor_id null
        }

        String sql = """
                INSERT INTO public.audit_logs
                    (id, tenant_id, actor_id, action, entity_type, old_value, new_value, timestamp)
                VALUES (?, ?, ?::uuid, ?, ?, ?::jsonb, ?::jsonb, CURRENT_TIMESTAMP)
                """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, UUID.randomUUID());
            ps.setString(2, expectedSchema);
            ps.setString(3, actorId);
            ps.setString(4, "TENANT_ISOLATION_BREACH");
            ps.setString(5, "SQL_STATEMENT");
            ps.setString(6, "\"" + expectedSchema + "\"");
            ps.setString(7, "\"" + detectedSchema + "\"");
            ps.executeUpdate();
        } catch (Exception ex) {
            // Broad catch deliberately: this is a best-effort side write and must never
            // interfere with the isolation breach already being thrown to the caller.
            log.error("CRITICAL: Failed to persist tenant isolation breach to audit_logs. "
                    + "Manual investigation required — expected={} detected={}", expectedSchema, detectedSchema, ex);
        }
    }
}
