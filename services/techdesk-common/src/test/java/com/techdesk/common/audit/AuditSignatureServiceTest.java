package com.techdesk.common.audit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AuditSignatureServiceTest {

    private final AuditSignatureService svc = new AuditSignatureService("unit-test-secret");

    private final String tenant = "tenant_acme";
    private final UUID actor = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private final UUID entity = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private final LocalDateTime ts = LocalDateTime.of(2026, 7, 18, 10, 30, 15, 123_456_000);

    private String sign() {
        return svc.sign(tenant, actor, "TICKET_CREATED", "TICKET", entity,
                "{\"status\":\"OPEN\"}", "{\"status\":\"IN_PROGRESS\"}", ts);
    }

    @Test
    @DisplayName("Signature is deterministic and a 64-char lowercase hex digest")
    void deterministicHexDigest() {
        String a = sign();
        String b = sign();
        assertThat(a).isEqualTo(b);
        assertThat(a).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    @DisplayName("Different secret produces a different signature")
    void differentSecretDiffersSignature() {
        String other = new AuditSignatureService("a-different-secret").sign(
                tenant, actor, "TICKET_CREATED", "TICKET", entity,
                "{\"status\":\"OPEN\"}", "{\"status\":\"IN_PROGRESS\"}", ts);
        assertThat(other).isNotEqualTo(sign());
    }

    @Test
    @DisplayName("verify() returns true for an untampered row")
    void verifyTrueForGoodRow() {
        boolean ok = svc.verify(sign(), tenant, actor, "TICKET_CREATED", "TICKET", entity,
                "{\"status\":\"OPEN\"}", "{\"status\":\"IN_PROGRESS\"}", ts);
        assertThat(ok).isTrue();
    }

    @Test
    @DisplayName("verify() returns false when any signed field is mutated")
    void verifyFalseWhenTampered() {
        String good = sign();
        // action changed
        assertThat(svc.verify(good, tenant, actor, "TICKET_DELETED", "TICKET", entity,
                "{\"status\":\"OPEN\"}", "{\"status\":\"IN_PROGRESS\"}", ts)).isFalse();
        // new_value changed
        assertThat(svc.verify(good, tenant, actor, "TICKET_CREATED", "TICKET", entity,
                "{\"status\":\"OPEN\"}", "{\"status\":\"RESOLVED\"}", ts)).isFalse();
        // timestamp changed
        assertThat(svc.verify(good, tenant, actor, "TICKET_CREATED", "TICKET", entity,
                "{\"status\":\"OPEN\"}", "{\"status\":\"IN_PROGRESS\"}", ts.plusSeconds(1))).isFalse();
    }

    @Test
    @DisplayName("verify() returns false for a null (unsigned) signature")
    void verifyFalseForNullSignature() {
        assertThat(svc.verify(null, tenant, actor, "TICKET_CREATED", "TICKET", entity,
                null, null, ts)).isFalse();
    }

    @Test
    @DisplayName("Null-field canonicalization is stable and distinct from empty strings")
    void nullFieldsAreStable() {
        String withNulls = svc.sign(tenant, null, "LOGIN", null, null, null, null, ts);
        String again = svc.sign(tenant, null, "LOGIN", null, null, null, null, ts);
        assertThat(withNulls).isEqualTo(again);

        // An empty-string entityType must NOT collide with a null entityType (length-prefixing).
        String withEmpty = svc.sign(tenant, null, "LOGIN", "", null, null, null, ts);
        assertThat(withEmpty).isNotEqualTo(withNulls);
    }

    @Test
    @DisplayName("Sub-microsecond timestamp differences are normalized away before signing")
    void timestampNormalizedToMicros() {
        LocalDateTime nanos1 = LocalDateTime.of(2026, 7, 18, 10, 30, 15, 123_456_111);
        LocalDateTime nanos2 = LocalDateTime.of(2026, 7, 18, 10, 30, 15, 123_456_999);
        String s1 = svc.sign(tenant, actor, "A", "T", entity, null, null, nanos1);
        String s2 = svc.sign(tenant, actor, "A", "T", entity, null, null, nanos2);
        assertThat(s1).isEqualTo(s2);   // both truncate to ...123456
    }
}
