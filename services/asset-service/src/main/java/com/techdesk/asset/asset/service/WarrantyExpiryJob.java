package com.techdesk.asset.asset.service;

import com.techdesk.asset.asset.client.NotificationClient;
import com.techdesk.asset.asset.entity.Asset;
import com.techdesk.asset.asset.entity.AssetUser;
import com.techdesk.asset.asset.repository.AssetRepository;
import com.techdesk.asset.asset.repository.AssetUserRepository;
import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Daily job that alerts IT Managers about assets whose warranty expires within the configured
 * window. Runs outside any HTTP request, so there is no ambient TenantContext — it must
 * iterate every active tenant itself and set the context per-tenant before touching the
 * Hibernate repositories.
 *
 * <p>The active-tenant list is read via raw JDBC (not Hibernate): the TenantIsolationGuard
 * blocks any Hibernate SQL executed without a TenantContext, and the list read is a public-schema
 * bootstrap concern — the same raw-JDBC-for-public-schema pattern the guard itself uses.
 */
@Component
public class WarrantyExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(WarrantyExpiryJob.class);
    private static final String ROLE_IT_MANAGER = "IT_MANAGER";
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final DataSource dataSource;
    private final AssetRepository assetRepository;
    private final AssetUserRepository userRepository;
    private final NotificationClient notificationClient;
    private final int alertWindowDays;

    public WarrantyExpiryJob(DataSource dataSource,
                             AssetRepository assetRepository,
                             AssetUserRepository userRepository,
                             NotificationClient notificationClient,
                             @Value("${asset.warranty.alert-window-days:30}") int alertWindowDays) {
        this.dataSource = dataSource;
        this.assetRepository = assetRepository;
        this.userRepository = userRepository;
        this.notificationClient = notificationClient;
        this.alertWindowDays = alertWindowDays;
    }

    @Scheduled(cron = "${asset.warranty.cron:0 0 6 * * *}")
    public void alertExpiringWarranties() {
        List<String> schemas = activeTenantSchemas();
        log.info("Warranty-expiry job starting — {} active tenant(s)", schemas.size());
        for (String schema : schemas) {
            processTenant(schema);
        }
    }

    /** Runs the warranty check for a single tenant under its own TenantContext. */
    void processTenant(String schema) {
        try {
            TenantContext.set(new TenantContext.TenantInfo(schema, schema));

            LocalDate today = LocalDate.now();
            LocalDate cutoff = today.plusDays(alertWindowDays);
            List<Asset> expiring = assetRepository.findExpiringWarranties(today, cutoff);
            if (expiring.isEmpty()) {
                return;
            }

            String message = buildMessage(expiring);
            List<AssetUser> managers = userRepository.findByRoleAndStatus(ROLE_IT_MANAGER, STATUS_ACTIVE);
            for (AssetUser manager : managers) {
                notify(manager, expiring.size(), message);
            }
            log.info("Tenant {} — {} asset(s) expiring, notified {} manager(s)",
                    schema, expiring.size(), managers.size());

        } catch (Exception ex) {
            // One tenant's failure must not halt the others.
            log.error("Warranty-expiry processing failed for tenant {}", schema, ex);
        } finally {
            TenantContext.clear();
        }
    }

    private void notify(AssetUser manager, int count, String message) {
        try {
            notificationClient.send(new NotificationEventRequest(
                    manager.getId(),
                    manager.getEmail(),
                    NotificationType.WARRANTY_EXPIRY,
                    count + " asset warranty(ies) expiring soon",
                    message));
        } catch (Exception ex) {
            // Best-effort: a notification-service outage never breaks the job.
            log.warn("Failed to send warranty notification to {}", manager.getEmail(), ex);
        }
    }

    private String buildMessage(List<Asset> expiring) {
        StringBuilder sb = new StringBuilder("The following assets have warranties expiring within ")
                .append(alertWindowDays).append(" days:");
        for (Asset a : expiring) {
            sb.append("\n- ").append(a.getAssetTag()).append(" (").append(a.getName())
              .append("), expires ").append(a.getWarrantyExpiry());
        }
        return sb.toString();
    }

    /** Reads active tenant schemas from public.tenants via raw JDBC (no Hibernate/guard). */
    private List<String> activeTenantSchemas() {
        List<String> schemas = new ArrayList<>();
        String sql = "SELECT schema_name FROM public.tenants WHERE status = '" + STATUS_ACTIVE + "'";
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                schemas.add(rs.getString("schema_name"));
            }
        } catch (Exception ex) {
            log.error("Failed to read active tenant list for warranty job", ex);
        }
        return schemas;
    }
}
