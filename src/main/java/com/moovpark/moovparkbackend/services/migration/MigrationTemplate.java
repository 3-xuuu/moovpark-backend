package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * File mẫu Excel của Migration Center, sinh từ {@link MigrationField}: một sheet Hướng dẫn + một sheet RỖNG cho mỗi loại dữ liệu
 * (học viên, lớp, giáo viên, khách tiềm năng). Tiêu đề cột lấy đúng nhãn của trường nên khớp 100% khi tải lại — người dùng không
 * phải khớp cột bằng tay.
 *
 * <p>WHY ví dụ nằm ở sheet Hướng dẫn mà không phải dòng giả trong sheet dữ liệu?
 * <ul>
 *   <li>Sheet dữ liệu chỉ có tiêu đề thì engine tự bỏ qua ({@code MigrationWorkbook.profile} bỏ sheet không có dòng nào). Người dùng
 *       chỉ điền loại mình có; nếu để dòng giả "VÍ DỤ" ở mọi sheet, quên xoá là nhập luôn dữ liệu giả vào trung tâm.</li>
 *   <li>Sheet Hướng dẫn mang tên cố định ({@link #GUIDE_SHEET_VI}/{@link #GUIDE_SHEET_EN}) và bị {@code MigrationWorkbook.profile}
 *       bỏ qua, nên có đầy đủ chữ giải thích mà không bị coi là dữ liệu.</li>
 * </ul>
 *
 * <p>Chỉ dùng các nhãn mà {@link MigrationHeaderMatcher} nhận lại đúng chính trường đó ({@code MigrationTemplateTest} khoá điều này);
 * thiếu {@code class.teacherEmail}, {@code lead.note}, {@code credits.expiry} vì matcher không bao giờ gợi ý được chúng.
 */
final class MigrationTemplate {
    private MigrationTemplate() {}

    static final String GUIDE_SHEET_VI = "MoovPark - Hướng dẫn";
    static final String GUIDE_SHEET_EN = "MoovPark - Guide";

    /** Nhãn khác nhãn mặc định của trường: "Số buổi / khoá" bị matcher nhận nhầm thành cấp độ ("khoa" là từ đồng nghĩa của level). */
    private static final Map<String, String[]> HEADER_OVERRIDE = Map.of(
            "class.sessions", new String[]{"Số buổi", "Number of sessions"});

    private record DataSheet(String id, String nameVi, String nameEn, String rowVi, String rowEn,
                             String requiredVi, String requiredEn, List<String> fields) {}

    private static final List<DataSheet> SHEETS = List.of(
            new DataSheet("STUDENT", "Học viên", "Students", "một học viên", "one student",
                    "Họ tên học viên; SĐT hoặc email phụ huynh; Tên phụ huynh (khi là phụ huynh mới)",
                    "Student full name; parent phone or email; parent name (for a new parent)",
                    List.of("student.fullName", "student.dob", "student.gender", "parent.fullName", "parent.phone", "parent.email",
                            "parent.address", "class.name", "enrollment.startDate", "balance.paid", "balance.due",
                            "credits.remaining", "student.note")),
            new DataSheet("CLASS", "Lớp học", "Classes", "một lớp", "one class",
                    "Tên lớp", "Class name",
                    List.of("class.name", "class.externalId", "class.level", "class.schedule", "class.capacity", "class.sessions")),
            new DataSheet("TEACHER", "Giáo viên", "Teachers", "một giáo viên", "one teacher",
                    "Họ tên giáo viên; Email giáo viên", "Teacher full name; teacher email",
                    List.of("teacher.fullName", "teacher.email", "teacher.phone")),
            new DataSheet("LEAD", "Khách tiềm năng", "Leads", "một khách tiềm năng", "one prospect",
                    "Họ tên phụ huynh; SĐT hoặc email phụ huynh", "Parent full name; parent phone or email",
                    List.of("parent.fullName", "parent.phone", "parent.email", "lead.source", "lead.stage")));

    /** Giá trị ví dụ theo trường: [vi, en]. */
    private static final Map<String, String[]> EXAMPLE = Map.ofEntries(
            Map.entry("student.fullName", new String[]{"Nguyễn Văn A", "John Smith"}),
            Map.entry("student.dob", new String[]{"15/03/2016", "2016-03-15"}),
            Map.entry("student.gender", new String[]{"Nam", "Male"}),
            Map.entry("student.note", new String[]{"Dị ứng sữa", "Allergic to milk"}),
            Map.entry("parent.fullName", new String[]{"Nguyễn Thị B", "Jane Smith"}),
            Map.entry("parent.phone", new String[]{"0900000000", "+10000000000"}),
            Map.entry("parent.email", new String[]{"phuhuynh@example.com", "parent@example.com"}),
            Map.entry("parent.address", new String[]{"12 Đường ABC, Quận 1", "12 Main St"}),
            Map.entry("class.name", new String[]{"Ballet A", "Ballet A"}),
            Map.entry("class.externalId", new String[]{"BLA01", "BLA01"}),
            Map.entry("class.level", new String[]{"Cơ bản", "Beginner"}),
            Map.entry("class.schedule", new String[]{"Thứ 2, Thứ 4 17:30-18:30", "Mon, Wed 5:30-6:30pm"}),
            Map.entry("class.capacity", new String[]{"12", "12"}),
            Map.entry("class.sessions", new String[]{"24", "24"}),
            Map.entry("enrollment.startDate", new String[]{"01/09/2025", "2025-09-01"}),
            Map.entry("balance.paid", new String[]{"3000000", "3000"}),
            Map.entry("balance.due", new String[]{"1500000", "1500"}),
            Map.entry("credits.remaining", new String[]{"12", "12"}),
            Map.entry("teacher.fullName", new String[]{"Trần Văn C", "Alex Doe"}),
            Map.entry("teacher.email", new String[]{"giaovien@example.com", "teacher@example.com"}),
            Map.entry("teacher.phone", new String[]{"0900000001", "+10000000001"}),
            Map.entry("lead.source", new String[]{"Facebook", "Facebook"}),
            Map.entry("lead.stage", new String[]{"Đã tư vấn", "Consulted"}));

    /** Tiêu đề cột của 1 trường trong file mẫu. */
    static String header(String fieldKey, boolean vi) {
        String[] override = HEADER_OVERRIDE.get(fieldKey);
        if (override != null) return vi ? override[0] : override[1];
        MigrationField f = MigrationField.fromKey(fieldKey);
        if (f == null) throw new IllegalStateException("Unknown template field: " + fieldKey);
        return vi ? f.labelVi : f.labelEn;
    }

    static String guideSheetName(boolean vi) { return vi ? GUIDE_SHEET_VI : GUIDE_SHEET_EN; }

    /** @param lang "vi" → tiếng Việt, còn lại tiếng Anh. */
    static byte[] build(String lang) {
        boolean vi = "vi".equalsIgnoreCase(lang);
        try (Workbook wb = new XSSFWorkbook()) {
            CellStyle title = style(wb, true, 14, null);
            CellStyle bold = style(wb, true, 11, null);
            CellStyle head = style(wb, true, 11, IndexedColors.PALE_BLUE);

            // Sheet hướng dẫn đứng đầu để người mở file đọc trước.
            Sheet guide = wb.createSheet(guideSheetName(vi));
            int r = 0;
            cell(guide, r++, 0, vi ? "MoovPark — File mẫu chuyển dữ liệu" : "MoovPark — data migration template", title);
            r++;
            cell(guide, r++, 0, vi ? "Cách dùng" : "How to use", bold);
            for (String line : vi ? GUIDE_VI : GUIDE_EN) cell(guide, r++, 0, line, null);
            r++;
            cell(guide, r, 0, vi ? "Sheet" : "Sheet", head);
            cell(guide, r, 1, vi ? "Mỗi dòng là" : "Each row is", head);
            cell(guide, r++, 2, vi ? "Cần có" : "Required", head);
            for (DataSheet d : SHEETS) {
                cell(guide, r, 0, vi ? d.nameVi : d.nameEn, null);
                cell(guide, r, 1, vi ? d.rowVi : d.rowEn, null);
                cell(guide, r++, 2, vi ? d.requiredVi : d.requiredEn, null);
            }
            for (DataSheet d : SHEETS) {
                r++;
                cell(guide, r++, 0, (vi ? "Ví dụ — " : "Example — ") + (vi ? d.nameVi : d.nameEn), bold);
                for (int c = 0; c < d.fields.size(); c++) {
                    cell(guide, r, c, header(d.fields.get(c), vi), head);
                    cell(guide, r + 1, c, EXAMPLE.get(d.fields.get(c))[vi ? 0 : 1], null);
                }
                r += 2;
            }
            guide.setColumnWidth(0, 28 * 256);
            guide.setColumnWidth(1, 28 * 256);
            guide.setColumnWidth(2, 60 * 256);
            for (int c = 3; c < 13; c++) guide.setColumnWidth(c, 24 * 256);

            // Mỗi loại một sheet rỗng chỉ có dòng tiêu đề.
            for (DataSheet d : SHEETS) {
                Sheet sheet = wb.createSheet(vi ? d.nameVi : d.nameEn);
                Row h = sheet.createRow(0);
                for (int c = 0; c < d.fields.size(); c++) {
                    Cell cell = h.createCell(c);
                    cell.setCellValue(header(d.fields.get(c), vi));
                    cell.setCellStyle(head);
                    sheet.setColumnWidth(c, 24 * 256);
                }
                sheet.createFreezePane(0, 1);
            }
            return ExcelImportSupport.toBytes(wb, "Could not build the template file.");
        } catch (IOException e) {
            throw new BusinessException("Could not build the template file.");
        }
    }

    private static final List<String> GUIDE_VI = List.of(
            "1. Chỉ điền vào sheet của loại dữ liệu bạn có (Học viên, Lớp học, Giáo viên, Khách tiềm năng). Sheet để trống sẽ được bỏ qua.",
            "2. Mỗi dòng là một bản ghi. Giữ nguyên dòng tiêu đề (dòng đầu tiên) của mỗi sheet.",
            "3. Tên cột có thể khác, hệ thống vẫn tự nhận — nhưng giữ nguyên thì khớp ngay, không phải chỉnh gì.",
            "4. Lưu file, rồi tải lên ở bước Tải file và chọn \"File gộp nhiều loại\".",
            "5. Sheet Hướng dẫn này không được nhập; bạn không cần xóa nó.");

    private static final List<String> GUIDE_EN = List.of(
            "1. Fill in only the sheets for the data you have (Students, Classes, Teachers, Leads). Empty sheets are ignored.",
            "2. Each row is one record. Keep the header row (the first row) of every sheet.",
            "3. Column names can differ and will still be recognised — but keeping them means everything matches right away.",
            "4. Save the file, then upload it in the Upload step and choose \"One file with several types\".",
            "5. This Guide sheet is not imported; you do not need to delete it.");

    private static CellStyle style(Workbook wb, boolean bold, int size, IndexedColors fill) {
        CellStyle s = wb.createCellStyle();
        Font f = wb.createFont();
        f.setBold(bold);
        f.setFontHeightInPoints((short) size);
        s.setFont(f);
        if (fill != null) {
            s.setFillForegroundColor(fill.getIndex());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        return s;
    }

    private static void cell(Sheet sheet, int rowIdx, int col, String value, CellStyle style) {
        Row row = sheet.getRow(rowIdx);
        if (row == null) row = sheet.createRow(rowIdx);
        Cell c = row.createCell(col);
        c.setCellValue(value);
        if (style != null) c.setCellStyle(style);
    }
}
