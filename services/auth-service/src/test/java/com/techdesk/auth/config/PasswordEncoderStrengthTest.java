package com.techdesk.auth.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the roadmap 6.4 requirement "BCrypt cost factor 12 minimum" against an accidental
 * downgrade. A BCrypt hash encodes its cost in the {@code $2a$<cost>$} prefix, so we assert
 * the encoder produces a cost-12 hash.
 */
class PasswordEncoderStrengthTest {

    @Test
    void passwordEncoderUsesBcryptStrength12() {
        // passwordEncoder() does not touch the injected UserDetailsService.
        PasswordEncoder encoder = new SecurityConfig(null).passwordEncoder();
        String hash = encoder.encode("some-password");
        assertThat(hash).startsWith("$2a$12$");
        assertThat(encoder.matches("some-password", hash)).isTrue();
    }
}
