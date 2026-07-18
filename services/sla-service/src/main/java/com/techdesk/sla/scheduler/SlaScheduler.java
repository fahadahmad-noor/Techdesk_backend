package com.techdesk.sla.scheduler;

import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.sla.tenant.TenantInfo;
import com.techdesk.sla.tenant.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Drives the two SLA background jobs. Each runs every 5 minutes and iterates over ALL active
 * tenant schemas: for each tenant it sets the {@link TenantContext} (so Hibernate routes to that
 * schema), delegates the transactional scan to {@link SlaScanService}, then clears the context.
 *
 * <p>The jobs are staggered (60s / 90s initial delay) so they don't both hammer the DB at once.
 */
@Component
public class SlaScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaScheduler.class);

    private final TenantRepository tenantRepository;
    private final SlaScanService slaScanService;

    public SlaScheduler(TenantRepository tenantRepository, SlaScanService slaScanService) {
        this.tenantRepository = tenantRepository;
        this.slaScanService = slaScanService;
    }

    // Job 1 — SLA warnings (approaching breach, ≤ 1 working hour remaining).
    @Scheduled(fixedDelayString = "${sla.scheduler.fixed-delay-ms:300000}", initialDelay = 60_000)
    public void checkSlaWarnings() {
        forEachActiveTenant("SLA-warning", slaScanService::scanWarnings);
    }

    // Job 2 — SLA breaches (deadline passed, ticket still open).
    @Scheduled(fixedDelayString = "${sla.scheduler.fixed-delay-ms:300000}", initialDelay = 90_000)
    public void markSlaBreaches() {
        forEachActiveTenant("SLA-breach", slaScanService::scanBreaches);
    }

    // Shared tenant-iteration wrapper: set context → scan → always clear context.
    private void forEachActiveTenant(String jobName, TenantScan scan) {
        List<TenantInfo> tenants = tenantRepository.findAllActiveTenants();
        log.debug("{} scan starting across {} active tenant(s)", jobName, tenants.size());

        for (TenantInfo tenant : tenants) {
            try {
                TenantContext.set(new TenantContext.TenantInfo(tenant.tenantId(), tenant.schemaName()));
                scan.run();
            } catch (Exception ex) {
                // One tenant's failure must not abort the sweep for the others.
                log.error("{} scan failed for tenant schema={}: {}",
                        jobName, tenant.schemaName(), ex.getMessage(), ex);
            } finally {
                TenantContext.clear();
            }
        }
    }

    @FunctionalInterface
    private interface TenantScan {
        void run();
    }
}
