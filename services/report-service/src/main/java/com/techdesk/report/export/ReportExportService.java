package com.techdesk.report.export;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.techdesk.report.assetutilization.AssetUtilizationResponse;
import com.techdesk.report.categorybreakdown.CategoryBreakdownResponse;
import com.techdesk.report.slabreaches.SlaBreachResponse;
import com.techdesk.report.staffperformance.StaffPerformanceRow;
import com.techdesk.report.ticketsummary.TicketSummaryResponse;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * Renders report DTOs as CSV or PDF byte streams for the export endpoint.
 * Rendering is deliberately generic: every export is a titled table, so each
 * report only has to supply its header row and data rows.
 */
@Service
public class ReportExportService {

    /** A report flattened to a titled table — the common shape all exports share. */
    public record Tabular(String title, List<String> headers, List<List<String>> rows) {}

    /* ------------------------------ flattening ------------------------------ */

    public Tabular flatten(TicketSummaryResponse r) {
        return new Tabular(
                "Ticket Summary (" + r.from().toLocalDate() + " to " + r.to().toLocalDate() + ")",
                List.of("Total", "Open", "Resolved", "Avg Resolution (h)"),
                List.of(List.of(
                        String.valueOf(r.total()),
                        String.valueOf(r.open()),
                        String.valueOf(r.resolved()),
                        String.format("%.1f", r.avgResolutionHours()))));
    }

    public Tabular flatten(List<StaffPerformanceRow> rows) {
        return new Tabular(
                "Staff Performance",
                List.of("Staff", "Resolved", "Avg Resolution (h)", "SLA Compliance", "Response Compliance"),
                rows.stream().map(s -> List.of(
                        s.staffName(),
                        String.valueOf(s.resolvedCount()),
                        String.format("%.1f", s.avgResolutionHours()),
                        String.format("%.0f%%", s.slaComplianceRate() * 100),
                        String.format("%.0f%%", s.responseComplianceRate() * 100))).toList());
    }

    public Tabular flatten(CategoryBreakdownResponse r) {
        return new Tabular(
                "Ticket Volume by Category",
                List.of("Category", "Tickets"),
                r.categories().stream()
                        .map(c -> List.of(c.categoryName(), String.valueOf(c.count()))).toList());
    }

    public Tabular flatten(AssetUtilizationResponse r) {
        return new Tabular(
                "Asset Utilization (" + String.format("%.0f%%", r.utilizationRate() * 100) + " in use)",
                List.of("Total", "Assigned", "Available", "Under Repair", "Other"),
                List.of(List.of(
                        String.valueOf(r.total()),
                        String.valueOf(r.assigned()),
                        String.valueOf(r.available()),
                        String.valueOf(r.underRepair()),
                        String.valueOf(r.other()))));
    }

    public Tabular flatten(SlaBreachResponse r) {
        // Three groupings folded into one table with a "Dimension" column.
        var rows = new java.util.ArrayList<List<String>>();
        r.byCategory().forEach(c -> rows.add(List.of("Category", c.name(), String.valueOf(c.breachCount()))));
        r.byStaff().forEach(s -> rows.add(List.of("Staff", s.name(), String.valueOf(s.breachCount()))));
        r.byPeriod().forEach(p -> rows.add(List.of("Period", p.period(), String.valueOf(p.breachCount()))));
        return new Tabular(
                "SLA Breaches (" + r.totalBreaches() + " total)",
                List.of("Dimension", "Name", "Breaches"),
                rows);
    }

    /* ------------------------------- rendering ------------------------------ */

    public byte[] toCsv(Tabular t) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", t.headers().stream().map(ReportExportService::escapeCsv).toList())).append("\r\n");
        for (List<String> row : t.rows()) {
            sb.append(String.join(",", row.stream().map(ReportExportService::escapeCsv).toList())).append("\r\n");
        }
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    public byte[] toPdf(Tabular t) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 48, 48);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 9);

            Paragraph title = new Paragraph(t.title(), titleFont);
            title.setSpacingAfter(12f);
            doc.add(title);

            PdfPTable table = new PdfPTable(t.headers().size());
            table.setWidthPercentage(100);
            for (String h : t.headers()) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(new Color(40, 44, 52));
                cell.setPadding(6f);
                cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                table.addCell(cell);
            }
            boolean shade = false;
            for (List<String> row : t.rows()) {
                for (String value : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(value, cellFont));
                    cell.setPadding(5f);
                    cell.setBorderColor(new Color(220, 220, 220));
                    if (shade) {
                        cell.setBackgroundColor(new Color(245, 246, 248));
                    }
                    table.addCell(cell);
                }
                shade = !shade;
            }
            if (t.rows().isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No data for this range", cellFont));
                empty.setColspan(t.headers().size());
                empty.setPadding(8f);
                table.addCell(empty);
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("PDF rendering failed", ex);
        }
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
