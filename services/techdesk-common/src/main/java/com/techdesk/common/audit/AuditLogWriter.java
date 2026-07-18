package com.techdesk.common.audit;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.sql.Types;
import java.util.UUID;

/**
 * Persists a signed audit row into {@code public.audit_logs} via a plain parameterised INSERT.
 *
 * <p>Deliberately JDBC, not JPA: it runs on the async listener thread which carries no
 * TenantContext, and the multi-tenancy StatementInspector guard in the producing services would
 * reject a JPA write with no active tenant. A direct INSERT into the fully-qualified public table
 * is immune to schema routing and needs no ThreadLocal state — every value comes from the event.</p>
 */
public class AuditLogWriter {

    // old_value/new_value are TEXT columns (see V5 migration): the HMAC is computed over the exact
    // string we store, so they must round-trip byte-for-byte. jsonb would reformat whitespace on
    // read-back and make every signature appear tampered.
    private static final String INSERT_SQL = """
            INSERT INTO public.audit_logs
                (id, tenant_id, actor_id, actor_email, action, entity_type, entity_id,
                 old_value, new_value, signature, ip_address, user_agent, timestamp)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;
    private final AuditSignatureService signatureService;

    public AuditLogWriter(JdbcTemplate jdbcTemplate, AuditSignatureService signatureService) {
        this.jdbcTemplate = jdbcTemplate;
        this.signatureService = signatureService;
    }

    /** Signs the event and inserts it. Throws on failure — the caller (listener) swallows. */
    public void write(AuditEvent e) {
        String signature = signatureService.sign(e);
        jdbcTemplate.update(INSERT_SQL, ps -> {
            ps.setObject(1, UUID.randomUUID());
            ps.setString(2, e.tenantId());
            ps.setObject(3, e.actorId());
            ps.setString(4, e.actorEmail());
            ps.setString(5, e.action());
            ps.setString(6, e.entityType());
            ps.setObject(7, e.entityId());
            setNullableString(ps, 8, e.oldValue());
            setNullableString(ps, 9, e.newValue());
            ps.setString(10, signature);
            ps.setString(11, e.ipAddress());
            ps.setString(12, e.userAgent());
            ps.setTimestamp(13, e.timestamp() == null ? null : Timestamp.valueOf(e.timestamp()));
        });
    }

    private static void setNullableString(java.sql.PreparedStatement ps, int idx, String value)
            throws java.sql.SQLException {
        if (value == null) {
            ps.setNull(idx, Types.VARCHAR);
        } else {
            ps.setString(idx, value);
        }
    }
}
