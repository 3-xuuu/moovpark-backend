package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.MetricColumn;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class ExecutiveDashboardExportService {

    private static final DateTimeFormatter AS_OF_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final ExecutiveDashboardService dashboardService;
    private final PdfRenderSupport pdfRenderSupport;

    public byte[] exportXlsx(User caller, LocalDate from, LocalDate to, MetricKey sort, boolean desc) {
        return exportXlsx(caller, null, from, to, sort, desc);
    }

    public byte[] exportPdf(User caller, LocalDate from, LocalDate to, MetricKey sort, boolean desc) {
        return exportPdf(caller, null, from, to, sort, desc);
    }

    public byte[] exportXlsx(User caller, Integer rootId, LocalDate from, LocalDate to, MetricKey sort, boolean desc) {
        return exportXlsx(caller, rootId, from, to, sort, desc, null);
    }

    public byte[] exportPdf(User caller, Integer rootId, LocalDate from, LocalDate to, MetricKey sort, boolean desc) {
        return exportPdf(caller, rootId, from, to, sort, desc, null);
    }

    // TC-E-18: the export reads the matrix through the same currency filter as the screen, so the file and the
    // dashboard can never disagree about which currency they show (the header prints matrix.currencyCode()).
    public byte[] exportXlsx(User caller, Integer rootId, LocalDate from, LocalDate to, MetricKey sort, boolean desc,
                             String currency) {
        BranchMatrixResponse matrix = dashboardService.getBranchMatrix(caller, rootId, from, to, sort, desc, currency);
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Branch Matrix");
            CellStyle titleStyle = style(workbook, true, IndexedColors.INDIGO.getIndex());
            CellStyle headerStyle = style(workbook, true, IndexedColors.GREY_25_PERCENT.getIndex());

            Row title = sheet.createRow(0);
            title.createCell(0).setCellValue("MoovPark Executive Branch Matrix");
            title.getCell(0).setCellStyle(titleStyle);
            // A metric under currency review is omitted, so the matrix can legitimately have zero columns (D1).
            if (!matrix.columns().isEmpty()) {
                sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, matrix.columns().size() * 3));
            }
            sheet.createRow(1).createCell(0).setCellValue("Period: " + matrix.from() + " - " + matrix.to());
            sheet.createRow(2).createCell(0).setCellValue("As of: " + formatAsOf(matrix) + " | Currency: " + matrix.currencyCode()
                    + (matrix.reviewRequired().isEmpty() ? "" : " | Review required: " + matrix.reviewRequired()));

            Row header = sheet.createRow(4);
            int column = 0;
            header.createCell(column++).setCellValue("Branch");
            for (MetricColumn metric : matrix.columns()) {
                header.createCell(column++).setCellValue(label(metric.key()));
                header.createCell(column++).setCellValue("Delta %");
                header.createCell(column++).setCellValue("Percentile");
            }
            header.forEach(cell -> cell.setCellStyle(headerStyle));

            int rowIndex = 5;
            for (BranchMatrixRow branch : matrix.rows()) {
                Row row = sheet.createRow(rowIndex++);
                column = 0;
                row.createCell(column++).setCellValue(branch.branchName());
                for (MetricColumn metric : matrix.columns()) {
                    MetricCell cell = branch.metrics().get(metric.key());
                    writeNumber(row.createCell(column++), cell == null ? null : cell.value());
                    writeNumber(row.createCell(column++), cell == null ? null : cell.deltaPercent());
                    writeNumber(row.createCell(column++), cell == null ? null : cell.percentile());
                }
            }
            for (int i = 0; i <= matrix.columns().size() * 3; i++) sheet.autoSizeColumn(i);
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not export executive dashboard Excel", e);
        }
    }

    public byte[] exportPdf(User caller, Integer rootId, LocalDate from, LocalDate to, MetricKey sort, boolean desc,
                            String currency) {
        BranchMatrixResponse matrix = dashboardService.getBranchMatrix(caller, rootId, from, to, sort, desc, currency);
        StringBuilder html = new StringBuilder("<html><head><meta charset='UTF-8'/><style>")
                .append("@page{size:A4 landscape;margin:12mm}body{font-family:'DejaVu Sans';font-size:8px;color:#111827}")
                .append("h1{font-size:16px;margin:0 0 4px}.meta{color:#6b7280;margin-bottom:10px}")
                .append("table{width:100%;border-collapse:collapse}th,td{border:1px solid #d1d5db;padding:4px;text-align:right}")
                .append("th{background:#eef2ff}th:first-child,td:first-child{text-align:left}</style></head><body>")
                .append("<h1>MoovPark Executive Branch Matrix</h1><div class='meta'>Period: ")
                .append(matrix.from()).append(" - ").append(matrix.to()).append(" | As of: ")
                .append(formatAsOf(matrix)).append(" | Currency: ").append(PdfRenderSupport.esc(matrix.currencyCode()))
                .append(matrix.reviewRequired().isEmpty() ? ""
                        : " | Review required: " + PdfRenderSupport.esc(matrix.reviewRequired().toString()))
                .append("</div><table><thead><tr><th>Branch</th>");
        for (MetricColumn metric : matrix.columns()) {
            html.append("<th>").append(label(metric.key())).append("</th><th>Delta %</th><th>Percentile</th>");
        }
        html.append("</tr></thead><tbody>");
        for (BranchMatrixRow branch : matrix.rows()) {
            html.append("<tr><td>").append(PdfRenderSupport.esc(branch.branchName())).append("</td>");
            for (MetricColumn metric : matrix.columns()) {
                MetricCell cell = branch.metrics().get(metric.key());
                html.append("<td>").append(value(cell == null ? null : cell.value())).append("</td>")
                        .append("<td>").append(value(cell == null ? null : cell.deltaPercent())).append("</td>")
                        .append("<td>").append(value(cell == null ? null : cell.percentile())).append("</td>");
            }
            html.append("</tr>");
        }
        html.append("</tbody></table></body></html>");
        return pdfRenderSupport.toPdf(html.toString(), "executive branch matrix", null);
    }

    private static CellStyle style(Workbook workbook, boolean bold, short fillColor) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(bold);
        style.setFont(font);
        style.setFillForegroundColor(fillColor);
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private static void writeNumber(Cell cell, Number value) {
        if (value != null) cell.setCellValue(value.doubleValue());
    }

    private static String value(Number value) {
        if (value == null) return "—";
        if (value instanceof BigDecimal decimal) return decimal.stripTrailingZeros().toPlainString();
        return String.format(java.util.Locale.ROOT, "%.1f", value.doubleValue());
    }

    private static String formatAsOf(BranchMatrixResponse matrix) {
        return AS_OF_FORMAT.format(matrix.asOf().atZone(ZoneId.systemDefault()));
    }

    private static String label(MetricKey key) {
        return switch (key) {
            case REVENUE -> "Revenue";
            case RECEIVABLE_OVERDUE -> "Overdue receivables";
            case ENROLLMENT_NET -> "Net enrollment";
            case CAPACITY -> "Capacity";
            case STAFF_COST_RATIO -> "Staff cost ratio";
            case SATISFACTION -> "Satisfaction";
        };
    }
}
