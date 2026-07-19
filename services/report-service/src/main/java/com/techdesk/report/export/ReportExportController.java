package com.techdesk.report.export;

import com.techdesk.report.assetutilization.AssetUtilizationService;
import com.techdesk.report.categorybreakdown.CategoryBreakdownService;
import com.techdesk.report.common.DateRange;
import com.techdesk.report.slabreaches.SlaBreachService;
import com.techdesk.report.staffperformance.StaffPerformanceService;
import com.techdesk.report.ticketsummary.TicketSummaryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * Backend-generated report downloads (roadmap "Export Capabilities"). Unlike the JSON report
 * endpoints, exports are synchronous: a download is user-initiated and the browser shows its
 * own progress, so the 202/job-polling contract is unnecessary here.
 */
@RestController
@RequestMapping("/api/reports/export")
@PreAuthorize("hasAnyRole('COMPANY_ADMIN','IT_MANAGER')")
public class ReportExportController {

    private final TicketSummaryService ticketSummaryService;
    private final StaffPerformanceService staffPerformanceService;
    private final CategoryBreakdownService categoryBreakdownService;
    private final AssetUtilizationService assetUtilizationService;
    private final SlaBreachService slaBreachService;
    private final ReportExportService exportService;

    public ReportExportController(TicketSummaryService ticketSummaryService,
                                  StaffPerformanceService staffPerformanceService,
                                  CategoryBreakdownService categoryBreakdownService,
                                  AssetUtilizationService assetUtilizationService,
                                  SlaBreachService slaBreachService,
                                  ReportExportService exportService) {
        this.ticketSummaryService = ticketSummaryService;
        this.staffPerformanceService = staffPerformanceService;
        this.categoryBreakdownService = categoryBreakdownService;
        this.assetUtilizationService = assetUtilizationService;
        this.slaBreachService = slaBreachService;
        this.exportService = exportService;
    }

    @GetMapping("/{type}")
    public ResponseEntity<byte[]> export(
            @PathVariable String type,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {

        DateRange range = DateRange.of(from, to);
        ReportExportService.Tabular table = switch (type) {
            case "ticket-summary" -> exportService.flatten(ticketSummaryService.build(range));
            case "staff-performance" -> exportService.flatten(staffPerformanceService.build(range));
            case "category-breakdown" -> exportService.flatten(categoryBreakdownService.build(range));
            case "asset-utilization" -> exportService.flatten(assetUtilizationService.build());
            case "sla-breaches" -> exportService.flatten(slaBreachService.build(range));
            default -> throw new ResponseStatusException(BAD_REQUEST, "Unknown report type: " + type);
        };

        byte[] body;
        MediaType mediaType;
        String extension;
        switch (format) {
            case "csv" -> {
                body = exportService.toCsv(table);
                mediaType = MediaType.parseMediaType("text/csv;charset=UTF-8");
                extension = "csv";
            }
            case "pdf" -> {
                body = exportService.toPdf(table);
                mediaType = MediaType.APPLICATION_PDF;
                extension = "pdf";
            }
            default -> throw new ResponseStatusException(BAD_REQUEST, "Unknown format: " + format + " (use csv or pdf)");
        }

        String filename = type + "_" + range.from().toLocalDate() + "_" + range.to().toLocalDate() + "." + extension;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(body);
    }
}
