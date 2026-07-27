package com.techdesk.common.audit;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Computes and verifies HMAC-SHA256 signatures over audit rows. The SAME instance/algorithm is
 * used by the writer (to sign at insert time) and by audit-service (to re-verify), so the
 * canonical serialization here is the single source of truth for what a signature covers.
 *
 * <p>Canonical form is length-prefixed to be injective: each field is encoded as
 * {@code <charLength>:<value>} (null → the sentinel {@code #}), joined by {@code |}. Length
 * prefixing means no field value — including free-form JSON in old/new value — can ever be
 * arranged to collide with a different field layout.</p>
 *
 * <p>Timestamps are truncated to microseconds before signing AND before storage so the value the
 * writer signs is byte-identical to the value audit-service reads back from Postgres (which stores
 * TIMESTAMP at microsecond precision), avoiding false-tamper reports from sub-microsecond drift.</p>
 */
public class AuditSignatureService {

    private static final Logger log = LoggerFactory.getLogger(AuditSignatureService.class);
    private static final String HMAC_ALGO = "HmacSHA256";
    private static final String NULL_SENTINEL = "#";

    private final String secret;

    public AuditSignatureService(@Value("${audit.hmac.secret:}") String secret) {
        this.secret = secret;
    }

    @PostConstruct
    void validateSecret() {
        if (secret == null || secret.isBlank()) {
            // Fail fast: an empty secret would make every signature forgeable and every verify
            // meaningless. Producing services must supply AUDIT_HMAC_SECRET.
            throw new IllegalStateException(
                    "audit.hmac.secret is not configured — refusing to start with an unsigned audit trail");
        }
    }

    /** Truncates to microseconds — call this everywhere a timestamp enters the signed set. */
    public static LocalDateTime normalizeTimestamp(LocalDateTime ts) {
        return ts == null ? null : ts.truncatedTo(ChronoUnit.MICROS);
    }

    /** Signs an event's captured fields; returns lowercase hex (64 chars). */
    public String sign(AuditEvent e) {
        return sign(e.tenantId(), e.actorId(), e.action(), e.entityType(), e.entityId(),
                e.oldValue(), e.newValue(), e.timestamp());
    }

    /** Signs the exact field set that defines a row's integrity. */
    public String sign(String tenantId, UUID actorId, String action, String entityType,
                       UUID entityId, String oldValue, String newValue, LocalDateTime timestamp) {
        String canonical = canonical(tenantId, actorId, action, entityType, entityId,
                oldValue, newValue, timestamp);
        return hmacHex(canonical);
    }

    /** Constant-time comparison of a stored signature against a freshly recomputed one. */
    public boolean verify(String storedSignature, String tenantId, UUID actorId, String action,
                          String entityType, UUID entityId, String oldValue, String newValue,
                          LocalDateTime timestamp) {
        if (storedSignature == null) {
            return false;   // an unsigned row cannot be proven authentic
        }
        String expected = sign(tenantId, actorId, action, entityType, entityId,
                oldValue, newValue, timestamp);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                storedSignature.getBytes(StandardCharsets.UTF_8));
    }

    private String canonical(String tenantId, UUID actorId, String action, String entityType,
                             UUID entityId, String oldValue, String newValue, LocalDateTime timestamp) {
        LocalDateTime ts = normalizeTimestamp(timestamp);
        StringBuilder sb = new StringBuilder(256);
        appendField(sb, tenantId);
        appendField(sb, actorId == null ? null : actorId.toString());
        appendField(sb, action);
        appendField(sb, entityType);
        appendField(sb, entityId == null ? null : entityId.toString());
        appendField(sb, oldValue);
        appendField(sb, newValue);
        appendField(sb, ts == null ? null : ts.toString());
        return sb.toString();
    }

    private void appendField(StringBuilder sb, String value) {
        if (value == null) {
            sb.append(NULL_SENTINEL).append('|');
        } else {
            sb.append(value.length()).append(':').append(value).append('|');
        }
    }

    private String hmacHex(String canonical) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
            byte[] digest = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
            return toHex(digest);
        } catch (Exception ex) {
            // HmacSHA256 is always available on a JVM; only a misconfigured key reaches here.
            log.error("Failed to compute audit HMAC", ex);
            throw new IllegalStateException("Unable to compute audit signature", ex);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }
}
