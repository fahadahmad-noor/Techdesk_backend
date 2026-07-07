package com.techdesk.user.config;

import com.techdesk.common.multitenancy.TenantConnectionProvider;
import com.techdesk.common.multitenancy.TenantIsolationGuard;
import com.techdesk.common.multitenancy.TenantSchemaResolver;
import org.hibernate.cfg.AvailableSettings;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Wires Hibernate SPI components — identical pattern to ticket-service for consistency
@Configuration
public class HibernateMultiTenancyConfig {

    private final TenantSchemaResolver resolver;
    private final TenantConnectionProvider connectionProvider;
    private final TenantIsolationGuard isolationGuard;

    public HibernateMultiTenancyConfig(TenantSchemaResolver resolver,
                                       TenantConnectionProvider connectionProvider,
                                       TenantIsolationGuard isolationGuard) {
        this.resolver = resolver;
        this.connectionProvider = connectionProvider;
        this.isolationGuard = isolationGuard;
    }

    @Bean
    public HibernatePropertiesCustomizer hibernateMultiTenancyCustomizer() {
        return props -> {
            props.put(AvailableSettings.MULTI_TENANT_CONNECTION_PROVIDER, connectionProvider);
            props.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, resolver);
            props.put("hibernate.session_factory.statement_inspector", isolationGuard);
        };
    }
}
