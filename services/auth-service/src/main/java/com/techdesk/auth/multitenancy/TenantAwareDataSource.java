package com.techdesk.auth.multitenancy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Wraps the application's primary {@link DataSource} and sets the PostgreSQL {@code search_path}
 * on every borrowed connection based on the schema stored in {@link TenantContextHolder}.
 *
 * <p>The {@code SET search_path} command is PostgreSQL-specific. On non-PostgreSQL databases
 * (e.g. H2 during tests) the command is intentionally skipped rather than executed, to avoid
 * SQL syntax errors. The database product name is checked on each connection because connection
 * pool implementations may return mixed connection types in edge cases.
 *
 * <p>TODO Phase 3.4: Replace with Hibernate {@code MultiTenantConnectionProvider}.
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    private static final Logger log = LoggerFactory.getLogger(TenantAwareDataSource.class);

    public TenantAwareDataSource(DataSource targetDataSource) {
        super(targetDataSource);
    }

    @Override
    public Connection getConnection() throws SQLException {
        Connection connection = super.getConnection();
        applyTenantSchema(connection);
        return connection;
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        Connection connection = super.getConnection(username, password);
        applyTenantSchema(connection);
        return connection;
    }

    /**
     * Sets the PostgreSQL {@code search_path} to {@code "<tenant_schema>, public"} so that both
     * tenant-scoped and shared (public) tables are reachable within the same connection.
     *
     * <p>Skipped entirely on non-PostgreSQL databases (detected via
     * {@link DatabaseMetaData#getDatabaseProductName()}) to maintain H2 / test compatibility.
     */
    private void applyTenantSchema(Connection connection) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();
        // getDatabaseProductName() returns e.g. "PostgreSQL", "H2", "MySQL" — case-insensitive check
        if (!meta.getDatabaseProductName().equalsIgnoreCase("PostgreSQL")) {
            log.debug("Skipping SET search_path — not a PostgreSQL connection ({})",
                    meta.getDatabaseProductName());
            return;
        }

        String schema     = TenantContextHolder.getCurrentSchema();
        String searchPath = (schema != null) ? schema + ", public" : "public";

        try (Statement stmt = connection.createStatement()) {
            stmt.execute("SET search_path TO " + searchPath);
            log.debug("Set search_path to: {}", searchPath);
        }
    }
}
