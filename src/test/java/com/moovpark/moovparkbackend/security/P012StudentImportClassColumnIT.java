package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/**
 * P0-12 (ROLE-AUDIT PHẦN 4, Đợt D, phần 2) — import học viên có điền cột Lớp bị
 * RECEPTION/SALES chặn cả file (400), CENTER/ACADEMIC vẫn dùng bình thường.
 */
class P012StudentImportClassColumnIT extends RoleAuditTestSupport {

    @BeforeEach
    void stubUnlimitedStudentQuota() {
        // Import chạm quotaValidator.resolve(STUDENT, ...) trước khi tới bất kỳ check
        // nào của test này — planQuotaValidator là @MockBean (RoleAuditTestSupport),
        // không tự trả gì nếu không stub → NPE ở studentQuota.remaining(). limit=-1 =
        // không giới hạn, khớp nhánh fail-open sẵn có trong PlanQuotaValidator.resolve().
        when(planQuotaValidator.resolve(eq(QuotaResource.STUDENT), any()))
                .thenReturn(new ResolvedQuota(QuotaResource.STUDENT, "Test Plan", -1, 0));
    }

    @Test
    @DisplayName("P0-12: RECEPTION import file có điền cột Lớp -> 400, từ chối cả file")
    void receptionCannotImportWithClassColumnFilled() throws Exception {
        Partner center = rootCenter("A");
        User reception = staffOf(center, StaffRole.RECEPTION);
        byte[] xlsx = buildWorkbook(new String[]{"Student Name", "Parent Email", "Class"},
                new String[][]{{"Test Student One", "parent1-" + uid() + "@test.local", "SomeClass"}});

        MvcResult r = mockMvc.perform(multipart("/api/partner/students/import")
                        .file(new MockMultipartFile("file", "import.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx))
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-12-import-a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(400, r.getResponse().getStatus(),
                "RECEPTION điền cột Lớp trong import phải bị từ chối cả file (P0-12).");
        assertTrue(body(r).contains("1"),
                "Thông báo phải liệt kê số dòng có điền lớp: " + body(r));
    }

    @Test
    @DisplayName("P0-12: RECEPTION import KHÔNG điền cột Lớp -> vẫn qua được (không phải 400 vì lý do này)")
    void receptionCanImportWithoutClassColumn() throws Exception {
        Partner center = rootCenter("B");
        User reception = staffOf(center, StaffRole.RECEPTION);
        byte[] xlsx = buildWorkbook(new String[]{"Student Name", "Parent Email", "Class"},
                new String[][]{{"Test Student Two", "parent2-" + uid() + "@test.local", ""}});

        MvcResult r = mockMvc.perform(multipart("/api/partner/students/import")
                        .file(new MockMultipartFile("file", "import.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx))
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P0-12-import-b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(400, r.getResponse().getStatus(),
                "RECEPTION không điền cột Lớp thì import vẫn phải dùng được bình thường.");
    }

    @Test
    @DisplayName("P0-12: CENTER (chủ) import có điền cột Lớp -> vẫn qua được")
    void ownerCanImportWithClassColumn() throws Exception {
        Partner center = rootCenter("C");
        User owner = ownerUserOf(center);
        byte[] xlsx = buildWorkbook(new String[]{"Student Name", "Parent Email", "Class"},
                new String[][]{{"Test Student Three", "parent3-" + uid() + "@test.local", "SomeClass"}});

        MvcResult r = mockMvc.perform(multipart("/api/partner/students/import")
                        .file(new MockMultipartFile("file", "import.xlsx",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx))
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P0-12-import-c] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(400, r.getResponse().getStatus(),
                "Chủ trường vẫn phải xếp lớp qua import được bình thường (P0-12 chỉ chặn RECEPTION/SALES).");
    }

    private byte[] buildWorkbook(String[] headers, String[][] rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Students");
            Row h = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) h.createCell(i).setCellValue(headers[i]);
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) row.createCell(c).setCellValue(rows[r][c]);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        }
    }
}
