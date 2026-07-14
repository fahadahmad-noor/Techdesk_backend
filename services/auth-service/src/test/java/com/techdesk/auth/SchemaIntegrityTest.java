package com.techdesk.auth;

import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Validates that all JPA {@code @Entity} mappings are internally self-consistent and that
 * Hibernate can materialise them against the configured database.
 *
 * <p><b>What this test checks (H2 / CI environment):</b><br>
 * The test profile uses {@code ddl-auto: create-drop} with an in-memory H2 database. Hibernate
 * generates the DDL from entity annotations on startup, then {@code validateMappedObjects()}
 * verifies that every mapped field resolves correctly against the generated schema. This catches:
 * <ul>
 *   <li>Missing {@code @Column} / {@code @Table} declarations</li>
 *   <li>Type mismatches between Java fields and generated column types</li>
 *   <li>Invalid constraint configurations (e.g. {@code nullable = false} on a field with no DB column)</li>
 * </ul>
 *
 * <p><b>What this test does NOT check:</b><br>
 * Schema drift between {@code @Entity} fields and the actual Flyway migration scripts. That
 * validation requires a live PostgreSQL database and runs as a separate integration-test stage
 * using Testcontainers ({@code ddl-auto: validate} against a Flyway-migrated schema).
 */
@SpringBootTest
@ActiveProfiles("test")
class SchemaIntegrityTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void allEntitiesMappedCorrectly() {
        SessionFactory sf = entityManager.getEntityManagerFactory()
            .unwrap(SessionFactory.class);
        
        assertDoesNotThrow(() -> {
            sf.getSchemaManager().validateMappedObjects();
        }, "Hibernate entity-to-schema mapping validation failed — check @Entity annotations and column definitions");
    }
}
