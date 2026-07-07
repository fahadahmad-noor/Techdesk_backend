package com.techdesk.auth;

import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@SpringBootTest
class SchemaIntegrityTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void allEntitiesMappedCorrectly() {
        // Forces Hibernate to validate all @Entity against live DB
        // Catches drift between @Entity fields and Flyway migrations
        // Runs in CI/CD, not on every boot
        SessionFactory sf = entityManager.getEntityManagerFactory()
            .unwrap(SessionFactory.class);
        
        assertDoesNotThrow(() -> {
            sf.getSchemaManager().validateMappedObjects();
        });
    }
}
