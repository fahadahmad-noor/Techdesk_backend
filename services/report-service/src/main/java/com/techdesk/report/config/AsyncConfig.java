package com.techdesk.report.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Thread pool for async report generation.
 *
 * <p>CRITICAL: async report methods run on these pooled threads, which do NOT inherit the
 * request thread's {@code TenantContext} (a ThreadLocal) or {@code SecurityContext}. Every
 * async report path must therefore re-establish {@code TenantContext} as its first action and
 * clear it in a {@code finally} block (see {@code ReportJobService}). Skipping the set trips
 * the tenant-isolation guard; skipping the clear leaks tenant state across pooled threads.
 */
@Configuration
public class AsyncConfig {

    @Bean(name = "reportExecutor")
    public Executor reportExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("report-async-");
        executor.initialize();
        return executor;
    }
}
