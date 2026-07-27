package com.techdesk.sla.tenant;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Reads the list of active tenants from {@code public.tenants} using a plain JdbcTemplate.
 *
 * <p>Deliberately NOT a Hibernate/JPA repository: the multi-tenancy StatementInspector guard
 * blocks any JPA query that runs without a TenantContext, and this lookup must run BEFORE any
 * tenant is selected (it is what decides which tenants to iterate). Fully-qualifying
 * {@code public.tenants} keeps it correct regardless of the connection's current search_path.
 */
@Repository
public class TenantRepository {

    private final JdbcTemplate jdbcTemplate;

    public TenantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<TenantInfo> findAllActiveTenants() {
        return jdbcTemplate.query(
                "SELECT id, schema_name FROM public.tenants WHERE status = 'ACTIVE'",
                (rs, rowNum) -> new TenantInfo(rs.getString("schema_name"), rs.getString("schema_name"))
        );
    }
}
