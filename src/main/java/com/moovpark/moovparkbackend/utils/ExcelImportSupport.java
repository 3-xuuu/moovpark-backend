package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.apache.poi.ss.usermodel.*;
import org.springframework.web.multipart.MultipartFile;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Helper dung chung cho MOI luong import Excel (hoc vien, hoc thuat, lop hoc...).
 *
 * WHY tach class util rieng?
 *   -> Cac buoc "doc file" giong het nhau o moi luong: validate duoi file, doc cell ra
 *      String an toan, nhan dien cot theo header da ngon ngu, bo dong trong. Nhet vao
 *      tung service se sao chep y nguyen 4-5 lan -> lech nhau khi sua.
 *   -> Phan RIENG cua tung luong (validate nghiep vu, dedupe, ghi DB) van nam o service.
 *
 * WHY static (khong phai @Component)?
 *   -> Thuan ham, khong state, khong phu thuoc bean nao -> khong can DI. Goi truc tiep
 *      re hon va de test.
 *
 * LUU Y: {@code StudentImportServiceImpl} co ban sao rieng cua vai helper nay tu truoc.
 *   KHONG refactor no sang day trong cung dot — luong hoc vien dang chay production,
 *   doi rui ro khong tuong xung voi loi ich. Class nay phuc vu cac luong MOI.
 */
public final class ExcelImportSupport {

    private ExcelImportSupport() {}

    /** Content-type chuan cua .xlsx — dung cho header response khi tra file mau. */
    public static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    // ───────────────────────── Validate file ─────────────────────────

    /**
     * Chan file rong / sai duoi ngay o bien gioi, TRUOC khi ton cong parse.
     *
     * @param emptyMessage      thong bao khi khong co file (da dich san theo lang caller).
     * @param wrongTypeMessage  thong bao khi duoi file khong phai .xlsx.
     */
    public static void validateXlsx(MultipartFile file, String emptyMessage, String wrongTypeMessage) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(emptyMessage);
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".xlsx")) {
            throw new BusinessException(wrongTypeMessage);
        }
    }

    /**
     * Mo workbook tu file upload, quy MOI loi dinh dang ve {@link BusinessException}.
     *
     * <p>WHY bat buoc phai co helper nay thay vi goi thang {@code WorkbookFactory.create}:
     * POI bao loi dinh dang bang RUNTIME exception rieng cua no —
     * {@code NotOfficeXmlFileException} (file khong phai OOXML),
     * {@code OLE2NotOfficeXmlFileException} (.xls cu doi ten thanh .xlsx),
     * {@code EncryptedDocumentException} (file dat mat khau). Chung KHONG phai IOException
     * nen mot khoi {@code catch (IOException)} se de chung lot ra ngoai → handler bat-tat-ca
     * tra 500 "unexpected error", user khong biet phai sua gi.</p>
     *
     * <p>WHY catch ca RuntimeException o day an toan: pham vi chi gom DUNG loi goi mo file.
     * Moi logic nghiep vu nam ngoai helper nen exception that su cua ta khong bi nuot.</p>
     *
     * @param formatMessage thong bao khi file khong phai .xlsx that (da dich san).
     * @param readFailMessage thong bao khi doc file that bai vi ly do khac.
     */
    public static Workbook openWorkbook(MultipartFile file, String formatMessage, String readFailMessage) {
        try {
            return WorkbookFactory.create(file.getInputStream());
        } catch (java.io.IOException e) {
            throw new BusinessException(readFailMessage);
        } catch (RuntimeException e) {
            throw new BusinessException(formatMessage);
        }
    }

    // ───────────────────────── Doc cell ─────────────────────────

    /**
     * Doc 1 cell ve String da trim.
     *
     * WHY DataFormatter (khong phai getStringCellValue)?
     *   -> getStringCellValue nem loi khi cell la so/ngay. DataFormatter tra ve DUNG gia tri
     *      user nhin thay tren Excel -> so dien thoai/ma so khong bi doi sang scientific
     *      notation (1.23E+10), ngay khong bi tra ve serial number.
     */
    public static String cell(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null || row == null) return "";
        Cell c = row.getCell(idx);
        if (c == null) return "";
        return formatter.formatCellValue(c).trim();
    }

    /** Dong duoc coi la trong khi MOI cot da nhan dien deu rong -> bo qua, khong bao loi. */
    public static boolean isBlankRow(Row row, Iterable<Integer> colIndexes, DataFormatter formatter) {
        if (row == null) return true;
        for (Integer idx : colIndexes) {
            if (!cell(row, idx, formatter).isBlank()) return false;
        }
        return true;
    }

    /**
     * Parse so nguyen duong tu cell text. Rong -> null (cho phep bo trong).
     *
     * @throws IllegalArgumentException khi khong parse duoc hoac <= 0 — caller bat de
     *         quy dong do thanh ERROR thay vi lam vo ca file.
     */
    public static Integer parsePositiveInt(String raw) {
        if (raw == null || raw.isBlank()) return null;
        // Excel co the tra "12" hoac "12.0" (cell numeric) -> cat phan thap phan .0 truoc khi parse.
        String cleaned = raw.trim().replaceAll("[.,]0+$", "");
        try {
            int v = Integer.parseInt(cleaned);
            if (v <= 0) throw new IllegalArgumentException("Not positive: " + raw);
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Unparseable number: " + raw);
        }
    }

    // ───────────────────────── Nhan dien cot ─────────────────────────

    /**
     * Chuan hoa chuoi de so khop header/gia tri: lowercase + bo dau tieng Viet + d gach ngang.
     *
     * WHY chi strip block "Combining Diacritical Marks" (U+0300–036F)?
     *   -> Do la block dau cua chu Latin. Ky tu Thai/Trung/Nhat KHONG nam trong block nay
     *      nen giu nguyen ven -> so khop 2 chieu on dinh cho ca 6 ngon ngu he thong ho tro.
     */
    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.replace('đ', 'd');
    }

    /**
     * Build map reverse-lookup: normalized(header o MOI ngon ngu) -> cot logic.
     *
     * WHY bat buoc phai co?
     *   -> User tai template bang tieng Thai thi header trong file la tieng Thai. Neu chi
     *      biet tu khoa VI/EN thi doc lai KHONG nhan ra cot -> import rong ma khong bao loi
     *      ro rang. Map nay cho phep nhan dien bat ke file duoc tai ve bang ngon ngu nao.
     *
     * @param cols       cac cot logic, DUNG thu tu vat ly cua template.
     * @param headerText (lang, index cot) -> text header da dich. Chinh la ham sinh header
     *                   khi build template -> hai chieu luon khop, khong the lech.
     */
    public static <C> Map<String, C> buildHeaderLookup(C[] cols, BiFunction<String, Integer, String> headerText) {
        Map<String, C> lookup = new HashMap<>();
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) {
            for (int i = 0; i < cols.length; i++) {
                // putIfAbsent: 2 ngon ngu co the trung header (vd "Email") -> giu ban dau tien.
                lookup.putIfAbsent(normalize(headerText.apply(lang, i)), cols[i]);
            }
        }
        return lookup;
    }

    // ───────────────────────── Build template ─────────────────────────

    /** Style header: in dam + nen xam, de user phan biet dong tieu de voi dong du lieu. */
    public static CellStyle headerStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    /** Ghi dong header + set do rong cot. Dung chung cho moi sheet cua moi template. */
    public static void writeHeader(Sheet sheet, String[] headers, CellStyle style) {
        Row header = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell c = header.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(style);
            sheet.setColumnWidth(i, 28 * 256); // ~28 ky tu
        }
    }

    /** Sheet huong dan: moi phan tu 1 dong, cot rong de doc het cau dai. */
    public static void writeGuideSheet(Sheet sheet, String[] lines) {
        for (int i = 0; i < lines.length; i++) {
            sheet.createRow(i).createCell(0).setCellValue(lines[i]);
        }
        sheet.setColumnWidth(0, 100 * 256);
    }

    // ───────────────────────── Dot A: gioi han / vi du / file loi danh dau ─────────────────────────

    /** Chan file qua lon TRUOC khi POI nap vao RAM. */
    public static void assertFileSize(MultipartFile file, int maxMb, String tooLargeMessage) {
        if (file != null && file.getSize() > maxMb * 1024L * 1024L) {
            throw new BusinessException(tooLargeMessage);
        }
    }

    /** Tong so dong du lieu (khong tinh header) tren cac sheet da cho. Sheet null bo qua. */
    public static int countDataRows(Sheet... sheets) {
        int n = 0;
        for (Sheet s : sheets) {
            if (s == null) continue;
            n += Math.max(0, s.getLastRowNum() - s.getFirstRowNum());
        }
        return n;
    }

    /**
     * Bang vi du o cuoi sheet Huong dan: 1 dong tieu de + header + cac dong mau.
     * WHY o day chu khong o sheet du lieu: dong mau o sheet du lieu tung bi user quen xoa →
     * tao ban ghi "vi du" that. Sheet du lieu chi con header.
     *
     * @return so dong ke tiep (de ghi tiep bang khac).
     */
    public static int writeExampleTable(Sheet guide, int startRow, String title, String[] headers,
                                        java.util.List<String[]> rows, CellStyle headerStyle) {
        int r = startRow;
        guide.createRow(r++).createCell(0).setCellValue(title);
        Row h = guide.createRow(r++);
        for (int i = 0; i < headers.length; i++) {
            Cell c = h.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(headerStyle);
        }
        for (String[] row : rows) {
            Row x = guide.createRow(r++);
            for (int i = 0; i < row.length; i++) x.createCell(i).setCellValue(row[i]);
        }
        return r + 1;
    }

    /** 1 dong ket qua de ghi vao file loi da danh dau. status = ten enum (CREATE/LINK/DUPLICATE/ERROR). */
    public record Annotation(String status, String message) {}

    /**
     * Ghi 2 cot «Ket qua» / «Ly do» vao cuoi moi sheet + to mau dong ERROR (hong) / DUPLICATE (vang).
     *
     * @param bySheet  key = ten sheet (null/"" = sheet dau tien) → (so dong Excel 1-based → annotation).
     */
    public static void annotate(Workbook wb, Map<String, Map<Integer, Annotation>> bySheet,
                                String resultLabel, String reasonLabel) {
        annotate(wb, bySheet, resultLabel, reasonLabel, status -> status);
    }

    /**
     * Như trên, nhưng chữ hiện ở cột «Ket qua» do {@code statusLabel} quyết định (vd dịch CREATE → "Tạo mới").
     * Màu dòng vẫn theo tên enum gốc, nên đổi chữ hiển thị không làm mất tô màu.
     */
    public static void annotate(Workbook wb, Map<String, Map<Integer, Annotation>> bySheet,
                                String resultLabel, String reasonLabel, java.util.function.Function<String, String> statusLabel) {
        CellStyle headerStyle = headerStyle(wb);
        CellStyle errorStyle = fill(wb, IndexedColors.ROSE);
        CellStyle dupStyle = fill(wb, IndexedColors.LIGHT_YELLOW);

        for (Map.Entry<String, Map<Integer, Annotation>> e : bySheet.entrySet()) {
            Sheet sheet = (e.getKey() == null || e.getKey().isBlank()) ? wb.getSheetAt(0) : wb.getSheet(e.getKey());
            if (sheet == null) continue;
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) continue;
            int resultCol = Math.max(header.getLastCellNum(), 0);
            int reasonCol = resultCol + 1;
            Cell hr = header.createCell(resultCol); hr.setCellValue(resultLabel); hr.setCellStyle(headerStyle);
            Cell hm = header.createCell(reasonCol); hm.setCellValue(reasonLabel); hm.setCellStyle(headerStyle);

            for (Map.Entry<Integer, Annotation> a : e.getValue().entrySet()) {
                int idx = a.getKey() - 1; // rowNumber 1-based → POI 0-based
                Row row = sheet.getRow(idx);
                if (row == null) row = sheet.createRow(idx);
                row.createCell(resultCol).setCellValue(statusLabel.apply(a.getValue().status()));
                row.createCell(reasonCol).setCellValue(a.getValue().message());
                CellStyle style = "ERROR".equals(a.getValue().status()) ? errorStyle
                        : "DUPLICATE".equals(a.getValue().status()) ? dupStyle : null;
                if (style == null) continue;
                for (int c = 0; c <= reasonCol; c++) {
                    Cell cell = row.getCell(c);
                    if (cell == null) cell = row.createCell(c);
                    cell.setCellStyle(style);
                }
            }
            sheet.setColumnWidth(resultCol, 14 * 256);
            sheet.setColumnWidth(reasonCol, 60 * 256);
        }
    }

    private static CellStyle fill(Workbook wb, IndexedColors color) {
        CellStyle s = wb.createCellStyle();
        s.setFillForegroundColor(color.getIndex());
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return s;
    }

    /** Workbook → bytes (.xlsx). */
    public static byte[] toBytes(Workbook wb, String failMessage) {
        try (java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new BusinessException(failMessage);
        }
    }
}
