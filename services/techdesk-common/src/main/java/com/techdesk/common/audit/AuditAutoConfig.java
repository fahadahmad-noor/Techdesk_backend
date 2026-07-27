package com.techdesk.common.audit;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import javax.sql.DataSource;
import java.util.concurrent.Executor;

/**
 * Auto-wires the shared audit pipeline into any service that has a DataSource (i.e. every service
 * that can write to public.audit_logs, plus audit-service itself). Registered as a Spring Boot
 * auto-configuration (see META-INF/spring/.../AutoConfiguration.imports) rather than a
 * component-scanned @Configuration so that:
 *   - it is evaluated AFTER DataSourceAutoConfiguration, making {@code @ConditionalOnBean(DataSource)}
 *     resolve correctly, and
 *   - infrastructure services with no DataSource (api-gateway is WebFlux + no DB, eureka-server
 *     doesn't even depend on techdesk-common) never instantiate the signing/writing beans and thus
 *     never require an AUDIT_HMAC_SECRET.
 */
@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@EnableAsync
@ConditionalOnClass(JdbcTemplate.class)
@ConditionalOnBean(DataSource.class)
public class AuditAutoConfig {

    /** Dedicated pool so async audit writes never contend with business @Async work. */
    @Bean("auditExecutor")
    public Executor auditExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("audit-");
        executor.initialize();
        return executor;
    }

    @Bean
    public AuditSignatureService auditSignatureService(
            @org.springframework.beans.factory.annotation.Value("${audit.hmac.secret:}") String secret) {
        return new AuditSignatureService(secret);
    }

    @Bean
    public AuditEventPublisher auditEventPublisher(ApplicationEventPublisher eventPublisher) {
        return new AuditEventPublisher(eventPublisher);
    }

    @Bean
    public AuditLogWriter auditLogWriter(JdbcTemplate jdbcTemplate,
                                         AuditSignatureService signatureService) {
        return new AuditLogWriter(jdbcTemplate, signatureService);
    }

    @Bean
    public AuditLogListener auditLogListener(AuditLogWriter writer) {
        return new AuditLogListener(writer);
    }
}
