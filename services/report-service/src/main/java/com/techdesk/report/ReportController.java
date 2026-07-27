package com.techdesk.report;

import com.techdesk.report.assetutilization.AssetUtilizationService;
import com.techdesk.report.categorybreakdown.CategoryBreakdownService;
import com.techdesk.report.common.DateRange;
import com.techdesk.report.common.ReportExecutionTemplate;
import com.techdesk.report.slabreaches.SlaBreachService;
import com.techdesk.report.staffperformance.StaffPerformanceService;
import com.techdesk.report.ticketsummary.TicketSummaryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * The five reporting endpoints. Each runs through {@link ReportExecutionTemplate}, which returns
 * 200 with the inline result for fast reports or 202 + jobId for reports exceeding the async
 * cutover. All endpoints are restricted to COMPANY_ADMIN / IT_MANAGER.
 */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
public class ReportController {

    private final TicketSummaryService ticketSummaryService;
    private final StaffPerformanceService staffPerformanceService;
    private final CategoryBreakdownService categoryBreakdownService;
    private final AssetUtilizationService assetUtilizationService;
    private final SlaBreachService slaBreachService;
    private final ReportExecutionTemplate template;

    public ReportController(TicketSummaryService ticketSummaryService,
                            StaffPerformanceService staffPerformanceService,
                            CategoryBreakdownService categoryBreakdownService,
                            AssetUtilizationService assetUtilizationService,
                            SlaBreachService slaBreachService,
                            ReportExecutionTemplate template) {
        this.ticketSummaryService = ticketSummaryService;
        this.staffPerformanceService = staffPerformanceService;
        this.categoryBreakdownService = categoryBreakdownService;
        this.assetUtilizationService = assetUtilizationService;
        this.slaBreachService = slaBreachService;
        this.template = template;
    }

    @GetMapping("/ticket-summary")
    public ResponseEntity<Object> ticketSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {
        DateRange range = DateRange.of(from, to);
        return template.execute("ticket-summary", params(from, to),
                () -> ticketSummaryService.build(range));
    }

    @GetMapping("/staff-performance")
    public ResponseEntity<Object> staffPerformance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {
        DateRange range = DateRange.of(from, to);
        return template.execute("staff-performance", params(from, to),
                () -> staffPerformanceService.build(range));
    }

    @GetMapping("/category-breakdown")
    public ResponseEntity<Object> categoryBreakdown(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {
        DateRange range = DateRange.of(from, to);
        return template.execute("category-breakdown", params(from, to),
                () -> categoryBreakdownService.build(range));
    }

    @GetMapping("/asset-utilization")
    public ResponseEntity<Object> assetUtilization() {
        // Snapshot report — no date range.
        return template.execute("asset-utilization", "", assetUtilizationService::build);
    }

    @GetMapping("/sla-breaches")
    public ResponseEntity<Object> slaBreaches(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {
        DateRange range = DateRange.of(from, to);
        return template.execute("sla-breaches", params(from, to),
                () -> slaBreachService.build(range));
    }

    private static String params(LocalDate from, LocalDate to) {
        return "from=" + from + "&to=" + to;
    }
}
