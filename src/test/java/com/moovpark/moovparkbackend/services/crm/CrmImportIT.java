package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.ImportReport;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Nhập khách từ Excel: xem trước không ghi, ghi thật idempotent, luật nguồn/đồng ý, báo lỗi theo dòng. */
@SpringBootTest
@ActiveProfiles("test")
class CrmImportIT {

    @Autowired CrmImportService importService;
    @Autowired CrmContactRepository contactRepository;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    /** Dựng file .xlsx: dòng đầu là tiêu đề, các dòng sau là dữ liệu. */
    private static MockMultipartFile xlsx(String[] header, String[]... rows) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("khach");
            writeRow(sheet.createRow(0), header);
            for (int i = 0; i < rows.length; i++) writeRow(sheet.createRow(i + 1), rows[i]);
            wb.write(out);
            return new MockMultipartFile("file", "khach.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void writeRow(Row row, String[] values) {
        for (int i = 0; i < values.length; i++) row.createCell(i).setCellValue(values[i]);
    }

    @Test
    @DisplayName("Xem trước đếm đúng mới/đã có/lỗi và KHÔNG ghi gì; nhập thật mới ghi")
    void dryRunThenRealImport() {
        String a = "imp-a-" + uid() + "@example.com";
        String b = "imp-b-" + uid() + "@example.com";
        var file = xlsx(new String[]{"email", "center_name", "contact_name", "province", "consent_note"},
                new String[]{a, "Sao Mai", "Lan", "Huế", "Khách đến quầy hội thảo"},
                new String[]{b, "Hoa Sen", "Mai", "Đà Nẵng", "Khách đến quầy hội thảo"},
                new String[]{"khong-phai-email", "X", "Y", "Z", "ghi chú"});

        ImportReport preview = importService.importXlsx(file, true, null);
        assertTrue(preview.dryRun());
        assertEquals(3, preview.totalRows());
        assertEquals(2, preview.created());
        assertEquals(0, preview.existing());
        assertEquals(1, preview.errorCount());
        assertEquals(4, preview.errors().get(0).row(), "dòng Excel thứ 4 (tiêu đề là dòng 1)");
        assertFalse(contactRepository.findByEmail(a).isPresent(), "xem trước không được ghi");

        ImportReport done = importService.importXlsx(file, false, null);
        assertEquals(2, done.created());
        CrmContact saved = contactRepository.findByEmail(a).orElseThrow();
        assertEquals(CrmSource.IMPORT, saved.getSource());
        assertEquals("Sao Mai", saved.getCenterName());
        assertEquals("Khách đến quầy hội thảo", saved.getConsentNote());

        ImportReport again = importService.importXlsx(file, false, null);
        assertEquals(0, again.created(), "nhập lại cùng file không tạo trùng");
        assertEquals(2, again.existing());
    }

    @Test
    @DisplayName("Email lặp trong cùng file chỉ tính một khách mới")
    void duplicateInsideFileCountsOnce() {
        String e = "dup-" + uid() + "@example.com";
        var file = xlsx(new String[]{"email", "consent_note"},
                new String[]{e, "nguồn A"}, new String[]{e.toUpperCase(), "nguồn A"});

        ImportReport preview = importService.importXlsx(file, true, null);

        assertEquals(1, preview.created());
        assertEquals(1, preview.existing());
    }

    @Test
    @DisplayName("Thiếu nguồn/đồng ý: cả file bị từ chối nếu không có cột lẫn câu chung; có câu chung thì dùng cho mọi dòng")
    void consentRule() {
        String e = "consent-" + uid() + "@example.com";
        var noConsentColumn = xlsx(new String[]{"email", "center_name"}, new String[]{e, "Sao Mai"});

        assertThrows(BusinessException.class, () -> importService.importXlsx(noConsentColumn, true, null));
        assertThrows(BusinessException.class, () -> importService.importXlsx(noConsentColumn, true, "   "));

        importService.importXlsx(noConsentColumn, false, "Danh sách hội thảo giáo dục 2026");
        assertEquals("Danh sách hội thảo giáo dục 2026", contactRepository.findByEmail(e).orElseThrow().getConsentNote());
    }

    @Test
    @DisplayName("Dòng không có nguồn riêng và không có câu chung bị báo lỗi theo dòng")
    void rowWithoutConsentIsRejected() {
        String withNote = "has-" + uid() + "@example.com";
        String without = "none-" + uid() + "@example.com";
        var file = xlsx(new String[]{"email", "consent_note"},
                new String[]{withNote, "có nguồn"}, new String[]{without, ""});

        ImportReport report = importService.importXlsx(file, false, null);

        assertEquals(1, report.created());
        assertEquals(1, report.errorCount());
        assertFalse(contactRepository.findByEmail(without).isPresent());
    }

    @Test
    @DisplayName("Nhận tiêu đề tiếng Việt có dấu")
    void vietnameseHeaders() {
        String e = "vi-" + uid() + "@example.com";
        var file = xlsx(new String[]{"Email", "Tên trung tâm", "Người liên hệ", "Số điện thoại", "Tỉnh/thành", "Nguồn"},
                new String[]{e, "Trung tâm Bình Minh", "Anh Nam", "0901234567", "Cần Thơ", "Hội thảo"});

        importService.importXlsx(file, false, null);

        CrmContact c = contactRepository.findByEmail(e).orElseThrow();
        assertEquals("Trung tâm Bình Minh", c.getCenterName());
        assertEquals("Anh Nam", c.getContactName());
        assertEquals("Cần Thơ", c.getProvince());
    }

    @Test
    @DisplayName("File không có cột email, file sai định dạng và file quá nhiều dòng đều bị từ chối")
    void rejectsBadFiles() {
        assertThrows(BusinessException.class,
                () -> importService.importXlsx(xlsx(new String[]{"center_name", "consent_note"}, new String[]{"a", "b"}), true, null));
        assertThrows(BusinessException.class, () -> importService.importXlsx(
                new MockMultipartFile("file", "khach.csv", "text/csv", "email\na@b.com".getBytes()), true, "x"));
        assertThrows(BusinessException.class, () -> importService.importXlsx(
                new MockMultipartFile("file", "khach.xlsx", "application/octet-stream", "không phải excel".getBytes()), true, "x"));

        String[][] rows = new String[CrmImportService.MAX_ROWS + 1][];
        for (int i = 0; i < rows.length; i++) rows[i] = new String[]{"r" + i + "@example.com", "n"};
        assertThrows(BusinessException.class,
                () -> importService.importXlsx(xlsx(new String[]{"email", "consent_note"}, rows), true, null));
    }
}
