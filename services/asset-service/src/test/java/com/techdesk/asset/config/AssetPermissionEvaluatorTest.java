package com.techdesk.asset.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SECURITY (Phase 6.4 review): an EMPLOYEE must NOT hold the tenant-wide ASSET_READ permission
 * (that would let them list every asset in the tenant and view others' assignment history).
 * They may only read their own assets via ASSET_READ_OWN.
 */
class AssetPermissionEvaluatorTest {

    private final AssetPermissionEvaluator evaluator = new AssetPermissionEvaluator();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void authAs(String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                "user", null, java.util.List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("SECURITY: EMPLOYEE cannot hold tenant-wide ASSET_READ")
    void employeeHasNoTenantWideRead() {
        authAs("EMPLOYEE");
        assertThat(evaluator.hasPermission("user", "ASSET_READ")).isFalse();
        assertThat(evaluator.hasPermission("user", "ASSET_READ_OWN")).isTrue();
    }

    @Test
    @DisplayName("IT_STAFF retains tenant-wide ASSET_READ")
    void staffHasTenantWideRead() {
        authAs("IT_STAFF");
        assertThat(evaluator.hasPermission("user", "ASSET_READ")).isTrue();
        assertThat(evaluator.hasPermission("user", "ASSET_READ_OWN")).isTrue();
    }
}
