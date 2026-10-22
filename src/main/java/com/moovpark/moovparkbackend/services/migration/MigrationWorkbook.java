package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Đọc file nguồn (xlsx/xls/csv) thành sheet profile + duyệt dòng theo mapping.
 *
 * <p>Dò dòng header (SOURCE_FORMATS §5): dòng ĐẦU TIÊN có ≥ 2 ô khớp từ điển đồng nghĩa,
 * hoặc dòng đầu có ≥ 3 ô không rỗng nếu không dòng nào khớp — bỏ qua tiêu đề trang trí
 * ("DANH SÁCH HỌC VIÊN LỚP A") và header 2 dòng (lấy dòng dưới).
 *
 * <p>CSV được đổi thành workbook 1 sheet để phần còn lại chỉ xử lý POI.
 */
public final class MigrationWorkbook {
    private MigrationWorkbook() {}

    public static final int MAX_SAMPLE_ROWS = 5;
    public static final int MAX_HEADER_SCAN = 15;

    public record CellRow(String sheet, int rowNo, List<String> cells) {}

    public static Workbook open(byte[] bytes, String fileName) throws IOException {
        String name = fileName == null ? "" : fileName.toLowerCase();
        if (name.endsWith(".csv")) return csvToWorkbook(bytes);
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            return WorkbookFactory.create(in);
        }
    }

    /** Ngày POI format sẵn về yyyy-MM-dd để normalizer không phải đoán locale của Excel. */
    public static String cell(Row row, int idx, DataFormatter fmt) {
        if (row == null) return "";
        Cell c = row.getCell(idx);
        if (c == null) return "";
        if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
            return c.getLocalDateTimeCellValue().toLocalDate().toString();
        }
        if (c.getCellType() == CellType.FORMULA) {
            try {
                if (c.getCachedFormulaResultType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
                    return c.getLocalDateTimeCellValue().toLocalDate().toString();
                }
            } catch (Exception ignored) { /* rơi xuống formatter */ }
        }
        return fmt.formatCellValue(c).trim();
    }

    static boolean isTemplateGuide(String sheetName) {
        return MigrationTemplate.GUIDE_SHEET_VI.equals(sheetName) || MigrationTemplate.GUIDE_SHEET_EN.equals(sheetName);
    }

    /** Profile mọi sheet có dữ liệu. */
    public static List<SheetProfile> profile(Workbook wb) {
        DataFormatter fmt = new DataFormatter();
        List<SheetProfile> out = new ArrayList<>();
        for (int s = 0; s < wb.getNumberOfSheets(); s++) {
            Sheet sheet = wb.getSheetAt(s);
            // Sheet Hướng dẫn của file mẫu do chính MoovPark sinh ra: chỉ là chữ giải thích, không phải dữ liệu.
            if (isTemplateGuide(sheet.getSheetName())) continue;
            int headerRow = detectHeaderRow(sheet, fmt);
            if (headerRow < 0) continue;
            Row h = sheet.getRow(headerRow);
            int width = h.getLastCellNum();
            List<String> headers = new ArrayList<>();
            for (int i = 0; i < width; i++) headers.add(cell(h, i, fmt));
            // Cắt cột rỗng ở cuối.
            while (!headers.isEmpty() && headers.get(headers.size() - 1).isBlank()) headers.remove(headers.size() - 1);
            if (headers.isEmpty()) continue;

            List<List<String>> samples = new ArrayList<>();
            int rowCount = 0;
            for (int r = headerRow + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                List<String> cells = readCells(row, headers.size(), fmt);
                if (cells.stream().allMatch(String::isBlank)) continue;
                rowCount++;
                if (samples.size() < MAX_SAMPLE_ROWS) samples.add(cells);
            }
            if (rowCount == 0) continue;
            out.add(new SheetProfile(s, sheet.getSheetName(), headerRow, headers, samples, rowCount));
        }
        return out;
    }

    /** Duyệt mọi dòng dữ liệu của 1 sheet (bỏ dòng rỗng). rowNo = số dòng Excel 1-based. */
    public static void forEachRow(Workbook wb, SheetProfile profile, Consumer<CellRow> consumer) {
        Sheet sheet = wb.getSheetAt(profile.index());
        DataFormatter fmt = new DataFormatter();
        int width = profile.headers().size();
        for (int r = profile.headerRow() + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            List<String> cells = readCells(row, width, fmt);
            if (cells.stream().allMatch(String::isBlank)) continue;
            consumer.accept(new CellRow(profile.name(), r + 1, cells));
        }
    }

    private static List<String> readCells(Row row, int width, DataFormatter fmt) {
        List<String> cells = new ArrayList<>(width);
        for (int i = 0; i < width; i++) cells.add(cell(row, i, fmt));
        return cells;
    }

    static int detectHeaderRow(Sheet sheet, DataFormatter fmt) {
        int bestRow = -1, bestScore = 0;
        int firstNonEmptyWide = -1;
        int limit = Math.min(sheet.getLastRowNum(), sheet.getFirstRowNum() + MAX_HEADER_SCAN);
        for (int r = sheet.getFirstRowNum(); r <= limit; r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;
            int nonEmpty = 0, matched = 0;
            for (int i = 0; i < row.getLastCellNum(); i++) {
                String v = cell(row, i, fmt);
                if (v.isBlank()) continue;
                nonEmpty++;
                if (MigrationHeaderMatcher.match(v) != null) matched++;
            }
            if (nonEmpty >= 3 && firstNonEmptyWide < 0) firstNonEmptyWide = r;
            if (matched >= 2 && matched > bestScore) {
                bestScore = matched;
                bestRow = r;
                if (matched >= 4) break; // đủ chắc, không dò tiếp (header 2 dòng: dòng dưới thường khớp nhiều hơn)
            }
        }
        return bestRow >= 0 ? bestRow : firstNonEmptyWide;
    }

    /** Fingerprint = SHA-256 của header chuẩn hoá theo từng sheet → nhớ mapping theo tenant. */
    public static String fingerprint(List<SheetProfile> profiles) {
        StringBuilder sb = new StringBuilder();
        for (SheetProfile p : profiles) {
            sb.append(MigrationNormalizer.norm(p.name())).append('|');
            for (String h : p.headers()) sb.append(MigrationNormalizer.norm(h)).append(',');
            sb.append('\n');
        }
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : d) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString(sb.toString().hashCode());
        }
    }

    // ───────────────────────── CSV ─────────────────────────

    private static Workbook csvToWorkbook(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) text = text.substring(1);
        char sep = text.chars().filter(c -> c == ';').count() > text.chars().filter(c -> c == ',').count() ? ';' : ',';
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet("CSV");
        int r = 0;
        for (List<String> fields : parseCsv(text, sep)) {
            Row row = sheet.createRow(r++);
            for (int i = 0; i < fields.size(); i++) row.createCell(i).setCellValue(fields.get(i));
        }
        return wb;
    }

    static List<List<String>> parseCsv(String text, char sep) {
        List<List<String>> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') { field.append('"'); i++; }
                    else quoted = false;
                } else field.append(ch);
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == sep) {
                cur.add(field.toString()); field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                cur.add(field.toString()); field.setLength(0);
                rows.add(cur); cur = new ArrayList<>();
            } else field.append(ch);
        }
        if (field.length() > 0 || !cur.isEmpty()) { cur.add(field.toString()); rows.add(cur); }
        return rows;
    }
}
