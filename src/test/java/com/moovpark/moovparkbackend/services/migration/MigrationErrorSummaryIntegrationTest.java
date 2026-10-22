package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.repositories.MigrationJobRepository;
import com.moovpark.moovparkbackend.repositories.MigrationRowRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.migration.MigrationService.ErrorGroup;
import com.moovpark.moovparkbackend.services.migration.MigrationService.ErrorSummary;
import com.moovpark.moovparkbackend.services.migration.MigrationService.RowView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Chạy trên Postgres thật + Flyway (V83.1 thêm code/params_json): khoá việc gom lỗi theo nguyên nhân và lọc theo mã,
 * kể cả dòng cũ chưa có mã (code NULL).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MigrationErrorSummaryIntegrationTest {

    private static final int ROOT = 987_001;

    @Autowired MigrationService service;
    @Autowired MigrationJobRepository jobRepository;
    @Autowired MigrationRowRepository rowRepository;

    private MigrationJob job;
    private final CallerContext owner = new CallerContext(CallerContext.Persona.ROOT_OWNER, ROOT, ROOT, true, null, null, true,
            "Root", "Root", List.of(), null, null, List.of());

    @BeforeEach
    void seed() {
        job = jobRepository.saveAndFlush(MigrationJob.builder().rootPartnerId(ROOT).status(MigrationJob.Status.PREVIEWED).build());
        int n = 2; // dòng nguồn bắt đầu từ 2 (dòng 1 là header)
        for (int i = 0; i < 3; i++) save(n++, "PARENT", MigrationRow.Status.ERROR, "PARENT_CONTACT_REQUIRED", null, "Parent phone or email is required.");
        for (int i = 0; i < 2; i++) save(n++, "STUDENT", MigrationRow.Status.ERROR, "STUDENT_DOB_UNREADABLE", "{\"value\":\"abc" + i + "\"}", "Unreadable date of birth: abc" + i);
        save(n++, "PARENT", MigrationRow.Status.ERROR, null, null, "Some message written before codes existed");
        save(n++, "STUDENT", MigrationRow.Status.CREATE, "STUDENT_NEW", null, "New student.");
        // Pha COMMIT không được lẫn vào preview.
        rowRepository.saveAndFlush(MigrationRow.builder().jobId(job.getId()).phase(MigrationRow.Phase.COMMIT).rowNo(2)
                .entityType("PARENT").status(MigrationRow.Status.ERROR).code("PARENT_CONTACT_REQUIRED").message("x").build());
    }

    @Test
    void groupsErrorsByCauseMostFrequentFirst_withSamplesAndOnlyThePreviewPhase() {
        ErrorSummary summary = service.errorSummary(job.getId(), owner);

        assertThat(summary.total()).isEqualTo(6); // 3 + 2 + 1 dòng cũ; CREATE và pha COMMIT không tính
        assertThat(summary.groups()).extracting(ErrorGroup::code, ErrorGroup::entityType, ErrorGroup::count)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("PARENT_CONTACT_REQUIRED", "PARENT", 3),
                        org.assertj.core.groups.Tuple.tuple("STUDENT_DOB_UNREADABLE", "STUDENT", 2),
                        org.assertj.core.groups.Tuple.tuple(null, "PARENT", 1));
        ErrorGroup contact = summary.groups().get(0);
        assertThat(contact.samples()).extracting(MigrationService.ErrorSample::rowNo).containsExactly(2, 3, 4);
        ErrorGroup dob = summary.groups().get(1);
        assertThat(dob.params()).containsEntry("value", "abc0");
        assertThat(summary.groups().get(2).message()).isEqualTo("Some message written before codes existed");
    }

    @Test
    void filtersRowsByCode_andUnclassifiedMeansRowsWithoutCode() {
        Page<RowView> byCode = service.rows(job.getId(), null, MigrationRow.Status.ERROR, "STUDENT_DOB_UNREADABLE", 0, 50, owner);
        assertThat(byCode.getContent()).hasSize(2)
                .allSatisfy(r -> assertThat(r.code()).isEqualTo("STUDENT_DOB_UNREADABLE"));
        assertThat(byCode.getContent().get(0).params()).containsEntry("value", "abc0");

        Page<RowView> legacy = service.rows(job.getId(), null, null, MigrationServiceImpl.UNCLASSIFIED, 0, 50, owner);
        assertThat(legacy.getContent()).hasSize(1);
        assertThat(legacy.getContent().get(0).code()).isNull();
        assertThat(legacy.getContent().get(0).params()).isEmpty();

        Page<RowView> everything = service.rows(job.getId(), null, null, null, 0, 50, owner);
        assertThat(everything.getTotalElements()).isEqualTo(7); // preview: 6 lỗi + 1 CREATE
    }

    private void save(int rowNo, String entity, MigrationRow.Status status, String code, String paramsJson, String message) {
        rowRepository.saveAndFlush(MigrationRow.builder().jobId(job.getId()).phase(MigrationRow.Phase.PREVIEW).sheet("S")
                .rowNo(rowNo).entityType(entity).status(status).code(code).paramsJson(paramsJson).message(message).name("n" + rowNo).build());
    }
}
