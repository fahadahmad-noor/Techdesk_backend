package com.techdesk.gadget.request.service;

import com.techdesk.common.multitenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// Periodically retries every gadget request stuck in IN_PROCUREMENT, in case an asset has
// since become available. Previously the ONLY way out of IN_PROCUREMENT was cancel() — a
// request routed to procurement (no stock, an asset-service outage, or a gadget type with no
// asset mapping like OTHER) sat there forever unless a human intervened. This job, plus the
// manual /retry-procurement endpoint, closes that gap.
@Component
public class ProcurementRetryJob {

    private static final Logger log = LoggerFactory.getLogger(ProcurementRetryJob.class);
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final DataSource dataSource;
    private final GadgetRequestService gadgetRequestService;

    public ProcurementRetryJob(DataSource dataSource, GadgetRequestService gadgetRequestService) {
        this.dataSource = dataSource;
        this.gadgetRequestService = gadgetRequestService;
    }

    @Scheduled(cron = "${gadget.procurement-retry.cron:0 */30 * * * *}")
    public void retryProcurement() {
        List<String> schemas = activeTenantSchemas();
        log.info("Procurement-retry job starting — {} active tenant(s)", schemas.size());
        for (String schema : schemas) {
            processTenant(schema);
        }
    }

    void processTenant(String schema) {
        try {
            TenantContext.set(new TenantContext.TenantInfo(schema, schema));
            int moved = gadgetRequestService.retryAllInProcurement();
            if (moved > 0) {
                log.info("Tenant {} — {} gadget request(s) moved out of IN_PROCUREMENT", schema, moved);
            }
        } catch (Exception ex) {
            // One tenant's failure must not halt the others.
            log.error("Procurement-retry processing failed for tenant {}", schema, ex);
        } finally {
            TenantContext.clear();
        }
    }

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
            log.error("Failed to read active tenant list for procurement-retry job", ex);
        }
        return schemas;
    }
}
