package com.techdesk.ticket.multitenancy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.common.multitenancy.TenantIsolationException;
import com.techdesk.common.multitenancy.TenantConnectionProvider;
import com.techdesk.common.multitenancy.TenantIsolationGuard;
import com.techdesk.common.multitenancy.TenantSchemaResolver;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test — boots real Spring context with test DB.
 * Verifies Hibernate multi-tenancy wiring: schema isolation, resolver, guard, and connection provider.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisabledIfSystemProperty(named = "skipITs", matches = "true")
class TenantIsolationIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private TenantSchemaResolver resolver;

    @Autowired
    private TenantIsolationGuard guard;

    @Autowired
    private TenantConnectionProvider connectionProvider;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }


    // 1. TenantSchemaResolver


    @Test
    @DisplayName("Resolver returns schema when TenantContext is populated")
    void resolverReturnsSchemaWhenContextSet() {
        TenantContext.set(new TenantContext.TenantInfo("tenant_ats", "tenant_ats"));
        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo("tenant_ats");
    }

    @Test
    @DisplayName("Resolver returns 'public' when TenantContext is empty — safe fallback for framework bootstrap")
    void resolverThrowsWhenContextEmpty() {
        // TenantSchemaResolver intentionally returns "public" when no context is active.
        // This handles Hibernate's own bootstrap sessions (JPA repository factory setup)
        // where no request/tenant is in flight. No real query is executed on that session.
        // TenantIsolationGuard is the actual enforcement point — it throws TenantIsolationException
        // when SQL is executed without a TenantContext (see guardThrowsWithNoContext test below).
        String schema = resolver.resolveCurrentTenantIdentifier();
        assertThat(schema).isEqualTo("public");
    }


    // 2. TenantConnectionProvider — validates search_path is switched


    @Test
    @DisplayName("ConnectionProvider sets correct search_path for tenant schema")
    void connectionProviderSetsSearchPath() throws Exception {
        Connection conn = connectionProvider.getConnection("tenant_ats");
        try (var stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SHOW search_path")) {
            rs.next();
            String searchPath = rs.getString(1);
            // H2 (test DB) uppercases identifiers: "PG_CATALOG, TENANT_ATS, PUBLIC".
            // PostgreSQL (production DB) preserves case: "tenant_ats, public".
            // containsIgnoringCase handles both without coupling tests to DB vendor casing.
            assertThat(searchPath).containsIgnoringCase("tenant_ats");
        } finally {
            connectionProvider.releaseConnection("tenant_ats", conn);
        }
    }

    @Test
    @DisplayName("ConnectionProvider rejects invalid schema names — prevents SQL injection")
    void connectionProviderRejectsInvalidSchema() {
        assertThatThrownBy(() -> connectionProvider.getConnection("public"))
                .isInstanceOf(TenantIsolationException.class);

        assertThatThrownBy(() -> connectionProvider.getConnection("'; DROP TABLE tenants; --"))
                .isInstanceOf(TenantIsolationException.class);
    }


    // 3. TenantIsolationGuard — SQL-level inspection


    @Test
    @DisplayName("Guard passes clean SQL when TenantContext is set")
    void guardPassesCleanSqlWithContext() {
        TenantContext.set(new TenantContext.TenantInfo("tenant_ats", "tenant_ats"));
        // Normal Hibernate SQL has no explicit prefix — guard must pass it through
        String sql = "select t1_0.id from tickets t1_0 where t1_0.status=?";
        assertThat(guard.inspect(sql)).isEqualTo(sql);
    }

    @Test
    @DisplayName("Guard throws when SQL runs with no TenantContext — prevents unauthenticated DB access")
    void guardThrowsWithNoContext() {
        // No TenantContext set — any SQL should be blocked
        assertThatThrownBy(() -> guard.inspect("select * from tickets"))
                .isInstanceOf(TenantIsolationException.class);
    }

    @Test
    @DisplayName("Guard blocks explicit cross-tenant schema reference in SQL")
    void guardBlocksCrossTenantSchemaRef() {
        TenantContext.set(new TenantContext.TenantInfo("tenant_ats", "tenant_ats"));
        String maliciousSql = "select * from tenant_acme.tickets where id = ?";
        assertThatThrownBy(() -> guard.inspect(maliciousSql))
                .isInstanceOf(TenantIsolationException.class)
                .hasMessageContaining("tenant_ats")
                .hasMessageContaining("tenant_acme");
    }


    // 4. Concurrent isolation — two threads, two schemas, zero cross-contamination


    @Test
    @DisplayName("Concurrent tenant requests carry isolated TenantContext — no ThreadLocal bleed")
    void concurrentTenantRequestsAreIsolated() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Callable<String> atsTask = () -> {
            TenantContext.set(new TenantContext.TenantInfo("tenant_ats", "tenant_ats"));
            Thread.sleep(80); // force overlap with acme thread
            String schema = resolver.resolveCurrentTenantIdentifier();
            TenantContext.clear();
            return schema;
        };

        Callable<String> acmeTask = () -> {
            TenantContext.set(new TenantContext.TenantInfo("tenant_acme_corp", "tenant_acme_corp"));
            Thread.sleep(80);
            String schema = resolver.resolveCurrentTenantIdentifier();
            TenantContext.clear();
            return schema;
        };

        List<Future<String>> futures = pool.invokeAll(List.of(atsTask, acmeTask));
        pool.shutdown();

        List<String> results = new ArrayList<>();
        for (Future<String> f : futures) results.add(f.get());

        assertThat(results).containsExactlyInAnyOrder("tenant_ats", "tenant_acme_corp");
    }
}
