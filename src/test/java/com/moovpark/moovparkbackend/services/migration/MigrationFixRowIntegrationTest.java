package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.migration.MigrationService.EditableField;
import com.moovpark.moovparkbackend.services.migration.MigrationService.EditableRow;
import com.moovpark.moovparkbackend.services.migration.MigrationService.JobDetail;
import com.moovpark.moovparkbackend.services.migration.MigrationService.RowFixResult;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * "Sửa lỗi ngay trên màn hình" từ đầu đến cuối trên Postgres thật: tải file → xem trước → mở form sửa dòng → lưu →
 * chỉ dòng đó được kiểm lại → summary đổi theo → chạy lại xem trước vẫn giữ chỉnh sửa (vì run cũng đọc từ đó).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = {
        "app.migration.ai-mapping=false",
        "app.migration.storage-dir=${java.io.tmpdir}/moovpark-migration-it",
})
class MigrationFixRowIntegrationTest {

    @Autowired MigrationService service;
    @Autowired PartnerRepository partnerRepository;
    @Autowired UserRepository userRepository;

    private CallerContext owner;
    private User ownerUser;

    @BeforeEach
    void tenant() {
        ownerUser = userRepository.saveAndFlush(User.builder()
                .username("fixrow-" + System.nanoTime() + "@test.local").password("x").roles(Set.of(UserRole.PARTNER)).build());
        Partner root = partnerRepository.saveAndFlush(Partner.builder()
                .userId(ownerUser.getId()).name("Fix Root " + System.nanoTime()).type(PartnerType.CENTER).country("VN").sourceLang("vi").build());
        owner = new CallerContext(CallerContext.Persona.ROOT_OWNER, root.getId(), root.getId(), true, null, null, true,
                "Root", "Root", List.of(), null, null, List.of());
    }

    @Test
    void fixingARowRechecksOnlyThatRowAndKeepsTheEditAcrossPreviews() throws IOException {
        JobDetail created = uploadStudents(
                new String[]{"Bé A", "15/03/2016", "Phụ huynh A", ""},               // dòng 2: thiếu SĐT/email PH
                new String[]{"Bé B", "15/03/2016", "Phụ huynh B", "0900000002"},      // dòng 3: hợp lệ
                new String[]{"Bé C", "không phải ngày", "Phụ huynh C", "0900000003"}); // dòng 4: ngày sinh sai
        long jobId = created.id();
        service.updateMapping(jobId, created.mapping(), false, owner);
        JobDetail previewed = service.preview(jobId, owner);
        assertThat(previewed.summary().errors).isEqualTo(2);

        // Form sửa: trường liên quan lỗi hiện trước (cả email — file không có cột email), có giá trị hiện tại.
        EditableRow form = service.sourceRow(jobId, "HS", 2, owner);
        assertThat(form.entityType()).isEqualTo("STUDENT");
        assertThat(form.fields()).extracting(EditableField::key).startsWith("parent.phone", "parent.email");
        assertThat(form.fields()).filteredOn(EditableField::focus).extracting(EditableField::key)
                .containsExactly("parent.phone", "parent.email");
        assertThat(form.fields()).filteredOn(f -> f.key().equals("student.fullName")).singleElement()
                .satisfies(f -> { assertThat(f.value()).isEqualTo("Bé A"); assertThat(f.focus()).isFalse(); });

        // Sửa dòng 2 → hết lỗi dòng đó, summary giảm 1, dòng khác không bị đụng.
        RowFixResult fixed = service.fixRow(jobId, "HS", 2, Map.of("parent.phone", "0900000001"), owner);
        assertThat(fixed.rows()).extracting(MigrationService.RowView::status).doesNotContain(MigrationRow.Status.ERROR);
        assertThat(fixed.rows()).extracting(MigrationService.RowView::code).contains("STUDENT_NEW", "PARENT_NEW_CODE");
        assertThat(fixed.summary().errors).isEqualTo(1);
        assertThat(fixed.summary().byEntity.get("STUDENT")).containsEntry("CREATE", 2).containsEntry("ERROR", 1);

        // Form giờ báo trường đã sửa.
        assertThat(service.sourceRow(jobId, "HS", 2, owner).fields())
                .filteredOn(f -> f.key().equals("parent.phone")).singleElement()
                .satisfies(f -> { assertThat(f.value()).isEqualTo("0900000001"); assertThat(f.edited()).isTrue(); });

        // Sửa tiếp dòng 4 (ngày sinh) → hết lỗi.
        RowFixResult fixed2 = service.fixRow(jobId, "HS", 4, Map.of("student.dob", "15/03/2016"), owner);
        assertThat(fixed2.summary().errors).isZero();
        assertThat(service.errorSummary(jobId, owner).total()).isZero();

        // Chạy lại xem trước từ đầu: chỉnh sửa vẫn được áp (run cũng đọc cùng nguồn này) → vẫn 0 lỗi.
        assertThat(service.preview(jobId, owner).summary().errors).isZero();
    }

    @Test
    void stillBrokenAfterTheFix_reportsTheNewReasonInsteadOfPretendingItWorked() throws IOException {
        JobDetail created = uploadStudents(new String[]{"Bé A", "15/03/2016", "Phụ huynh A", ""});
        long jobId = created.id();
        service.updateMapping(jobId, created.mapping(), false, owner);
        service.preview(jobId, owner);

        RowFixResult fixed = service.fixRow(jobId, "HS", 2, Map.of("parent.email", "khong-phai-email"), owner);

        assertThat(fixed.rows()).extracting(MigrationService.RowView::code).contains("PARENT_EMAIL_INVALID");
        assertThat(fixed.summary().errors).isEqualTo(1);
    }

    @Test
    void rejectsUnknownFieldsEmptyEditsRowsOutsideTheImportAndJobsThatAreNotWaiting() throws IOException {
        JobDetail created = uploadStudents(new String[]{"Bé A", "15/03/2016", "Phụ huynh A", ""});
        long jobId = created.id();
        service.updateMapping(jobId, created.mapping(), false, owner);

        // Chưa xem trước (MAPPED) → chưa có gì để sửa.
        assertThatThrownBy(() -> service.fixRow(jobId, "HS", 2, Map.of("parent.phone", "0900000001"), owner))
                .isInstanceOf(BusinessException.class);

        service.preview(jobId, owner);
        assertThatThrownBy(() -> service.fixRow(jobId, "HS", 2, Map.of("not.a.field", "x"), owner))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Unknown target field");
        assertThatThrownBy(() -> service.fixRow(jobId, "HS", 2, Map.of(), owner)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.fixRow(jobId, "HS", 99, Map.of("parent.phone", "0900000001"), owner))
                .isInstanceOf(BusinessException.class).hasMessageContaining("not part of the import");
    }

    @Test
    void anotherCenterCannotTouchTheJob() throws IOException {
        JobDetail created = uploadStudents(new String[]{"Bé A", "15/03/2016", "Phụ huynh A", ""});
        long jobId = created.id();
        service.updateMapping(jobId, created.mapping(), false, owner);
        service.preview(jobId, owner);
        CallerContext stranger = new CallerContext(CallerContext.Persona.ROOT_OWNER, 999_999, 999_999, true, null, null, true,
                "X", "X", List.of(), null, null, List.of());

        assertThatThrownBy(() -> service.fixRow(jobId, "HS", 2, Map.of("parent.phone", "0900000001"), stranger))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> service.sourceRow(jobId, "HS", 2, stranger)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void countsHowManyPeopleWillGetAnEmailOnImport_andKeepsTheCountRightAfterAFix() throws IOException {
        JobDetail created = uploadStudents(
                new String[]{"Bé A", "15/03/2016", "Phụ huynh A", "", "a@example.com"},        // phụ huynh mới có email → sẽ nhận email
                new String[]{"Bé B", "15/03/2016", "Phụ huynh B", "0900000041", ""});         // chỉ có SĐT → in mã, không email
        long jobId = created.id();
        service.updateMapping(jobId, created.mapping(), false, owner);

        assertThat(service.preview(jobId, owner).summary().emailsToSend).isEqualTo(1);

        // Bỏ email, thay bằng SĐT → không còn ai nhận email.
        RowFixResult fixed = service.fixRow(jobId, "HS", 2, Map.of("parent.email", "", "parent.phone", "0900000042"), owner);
        assertThat(fixed.summary().emailsToSend).isZero();
        assertThat(fixed.summary().errors).isZero();
    }

    private JobDetail uploadStudents(String[]... rows) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("HS");
            // Dòng nào có cột thứ 5 thì dùng cả cột Email phụ huynh.
            boolean withEmail = java.util.Arrays.stream(rows).anyMatch(r -> r.length > 4);
            String[] header = withEmail
                    ? new String[]{"Họ tên học viên", "Ngày sinh", "Tên phụ huynh", "SĐT phụ huynh", "Email phụ huynh"}
                    : new String[]{"Họ tên học viên", "Ngày sinh", "Tên phụ huynh", "SĐT phụ huynh"};
            Row h = sheet.createRow(0);
            for (int c = 0; c < header.length; c++) h.createCell(c).setCellValue(header[c]);
            for (int i = 0; i < rows.length; i++) {
                Row r = sheet.createRow(i + 1);
                for (int c = 0; c < rows[i].length; c++) r.createCell(c).setCellValue(rows[i][c]);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            MockMultipartFile file = new MockMultipartFile("file", "hs.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
            return service.createJob(file, null, null, owner, ownerUser.getId());
        }
    }
}
