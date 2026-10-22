package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.migration.MigrationService.JobDetail;
import com.moovpark.moovparkbackend.services.migration.MigrationService.JobItem;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Đường GHI THẬT (async) từ đầu đến cuối — KHÔNG @Transactional vì worker chạy ở thread/transaction riêng và phải thấy dữ liệu đã commit.
 * Khoá ba điều mà test xem-trước không chứng minh được: chỉnh sửa tại chỗ có hiệu lực lúc ghi thật, tiến độ theo loại dữ liệu được ghi
 * lại, và xoá job nháp chỉ cho phép khi chưa ghi gì. Dọn dẹp bằng hoàn tác của chính tính năng rồi xoá phần còn lại.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.migration.ai-mapping=false",
        "app.migration.storage-dir=${java.io.tmpdir}/moovpark-migration-run-it",
})
class MigrationRunIntegrationTest {

    @Autowired MigrationService service;
    @Autowired PartnerRepository partnerRepository;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbc;

    private User ownerUser;
    private Partner root;
    private CallerContext owner;
    private final List<Long> jobIds = new ArrayList<>();

    @BeforeEach
    void tenant() {
        ownerUser = userRepository.saveAndFlush(User.builder()
                .username("runit-" + System.nanoTime() + "@test.local").password("x").roles(Set.of(UserRole.PARTNER)).build());
        root = partnerRepository.saveAndFlush(Partner.builder()
                .userId(ownerUser.getId()).name("Run Root " + System.nanoTime()).type(PartnerType.CENTER).country("VN").sourceLang("vi").build());
        owner = new CallerContext(CallerContext.Persona.ROOT_OWNER, root.getId(), root.getId(), true, null, null, true,
                "Root", "Root", List.of(), null, null, List.of());
    }

    @AfterEach
    void cleanUp() {
        for (Long id : jobIds) {
            try { service.rollback(id, owner); } catch (RuntimeException ignored) { /* job chưa chạy: không có gì để hoàn tác */ }
            jdbc.update("DELETE FROM migration_rows WHERE job_id = ?", id);
            jdbc.update("DELETE FROM migration_jobs WHERE id = ?", id);
        }
        partnerRepository.deleteById(root.getId());
        userRepository.deleteById(ownerUser.getId());
    }

    @Test
    void editsApplyOnTheRealRun_andProgressIsTrackedPerEntity() throws Exception {
        JobDetail created = upload(
                new String[]{"Bé A", "15/03/2016", "Phụ huynh A", ""},          // thiếu SĐT/email → lỗi, sẽ sửa tại chỗ
                new String[]{"Bé B", "15/03/2016", "Phụ huynh B", "0900000012"},
                new String[]{"Bé C", "15/03/2016", "Phụ huynh C", "0900000013"});
        long jobId = created.id();
        service.updateMapping(jobId, created.mapping(), false, owner);
        assertThat(service.preview(jobId, owner).summary().errors).isEqualTo(1);

        service.fixRow(jobId, "HS", 2, Map.of("parent.phone", "0900000011"), owner);

        // Hết lỗi thì chạy chặt (strict) được: nếu lúc ghi thật engine KHÔNG đọc chỉnh sửa, dòng 2 vẫn thiếu SĐT và job FAILED.
        assertThat(service.run(jobId, true, owner).status()).isEqualTo(MigrationJob.Status.RUNNING);
        JobDetail done = waitUntilFinished(jobId);

        assertThat(done.status()).as("error: %s", done.errorMessage()).isEqualTo(MigrationJob.Status.DONE);
        assertThat(done.summary().errors).isZero();
        assertThat(done.progressByEntity()).containsOnlyKeys("STUDENT");
        assertThat(done.progressByEntity().get("STUDENT").done()).isEqualTo(3);
        assertThat(done.progressByEntity().get("STUDENT").total()).isEqualTo(3);

        List<MigrationService.RowView> students = service.rows(jobId, MigrationRow.Phase.COMMIT, MigrationRow.Status.CREATE, null, 0, 50, owner)
                .getContent().stream().filter(r -> r.entityType().equals("STUDENT")).toList();
        assertThat(students).hasSize(3).allSatisfy(r -> assertThat(r.targetId()).isNotNull());
    }

    @Test
    void historyIsPagedAndFilteredByStatus_andOnlyUnimportedJobsCanBeDeleted() throws Exception {
        JobDetail first = upload(new String[]{"Bé A", "15/03/2016", "Phụ huynh A", "0900000021"});
        JobDetail second = upload(new String[]{"Bé B", "15/03/2016", "Phụ huynh B", "0900000022"});
        JobDetail third = upload(new String[]{"Bé C", "15/03/2016", "Phụ huynh C", "0900000023"});
        service.updateMapping(second.id(), second.mapping(), false, owner);
        service.preview(second.id(), owner);

        Page<JobItem> page = service.jobHistory(owner, null, 0, 2);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(JobItem::id).containsExactly(third.id(), second.id()); // mới nhất trước
        assertThat(service.jobHistory(owner, MigrationJob.Status.PREVIEWED, 0, 10).getContent()).extracting(JobItem::id)
                .containsExactly(second.id());

        service.deleteJob(first.id(), owner);                                   // DRAFT/MAPPED: xoá được
        assertThat(service.jobHistory(owner, null, 0, 10).getTotalElements()).isEqualTo(2);
        service.deleteJob(second.id(), owner);                                  // PREVIEWED: xoá được, kèm kết quả xem trước
        assertThat(jdbc.queryForObject("SELECT count(*) FROM migration_rows WHERE job_id = ?", Integer.class, second.id())).isZero();

        // Job đã ghi thì giữ lại để đối soát/hoàn tác.
        service.updateMapping(third.id(), third.mapping(), false, owner);
        service.preview(third.id(), owner);
        service.run(third.id(), true, owner);
        waitUntilFinished(third.id());
        assertThatThrownBy(() -> service.deleteJob(third.id(), owner)).isInstanceOf(BusinessException.class);
    }

    private JobDetail waitUntilFinished(long jobId) throws InterruptedException {
        for (int i = 0; i < 120; i++) {
            JobDetail d = service.getJob(jobId, owner);
            if (d.status() != MigrationJob.Status.RUNNING) return d;
            Thread.sleep(250);
        }
        throw new AssertionError("migration did not finish within 30s");
    }

    private JobDetail upload(String[]... rows) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("HS");
            String[] header = {"Họ tên học viên", "Ngày sinh", "Tên phụ huynh", "SĐT phụ huynh"};
            Row h = sheet.createRow(0);
            for (int c = 0; c < header.length; c++) h.createCell(c).setCellValue(header[c]);
            for (int i = 0; i < rows.length; i++) {
                Row r = sheet.createRow(i + 1);
                for (int c = 0; c < rows[i].length; c++) r.createCell(c).setCellValue(rows[i][c]);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            JobDetail job = service.createJob(new MockMultipartFile("file", "hs.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray()), null, null, owner, ownerUser.getId());
            jobIds.add(job.id());
            return job;
        }
    }
}
