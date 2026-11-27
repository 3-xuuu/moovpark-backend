package com.moovpark.moovparkbackend.services.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.MigrationJob;
import com.moovpark.moovparkbackend.models.MigrationRow;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.ParentProvisioningService;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.migration.MigrationEngine.ParsedRow;
import com.moovpark.moovparkbackend.services.migration.MigrationEngine.State;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.Summary;
import com.moovpark.moovparkbackend.services.migration.MigrationNormalizer.DateOrder;
import com.moovpark.moovparkbackend.services.migration.MigrationRequirements.Rule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Bảng "thông tin cần có" (MigrationRequirements, FE đánh dấu theo bảng này) phải đúng với những gì engine thật sự đòi.
 * Với mỗi nhóm trường: lấy một dòng hợp lệ, bỏ nhóm đó đi → engine phải báo lỗi nếu nhóm là bắt buộc.
 */
class MigrationRequirementsTest {

    private static final int ROOT = 7;

    private ParentRepository parentRepository;
    private MigrationEngine engine;

    @BeforeEach
    void setUp() {
        parentRepository = mock(ParentRepository.class);
        StudentRepository studentRepository = mock(StudentRepository.class);
        ClassRepository classRepository = mock(ClassRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        TeacherRepository teacherRepository = mock(TeacherRepository.class);
        StaffRepository staffRepository = mock(StaffRepository.class);
        LeadRepository leadRepository = mock(LeadRepository.class);
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        ExternalReferenceRepository extRepo = mock(ExternalReferenceRepository.class);
        Partner root = Partner.builder().country("VN").build();
        root.setId(ROOT);
        when(partnerRepository.findById(ROOT)).thenReturn(Optional.of(root));
        when(partnerRepository.findByParentId(ROOT)).thenReturn(List.of());
        when(parentRepository.findByPartnerId(ROOT)).thenReturn(List.of());
        when(studentRepository.findDedupeTuplesByRootTenantId(ROOT)).thenReturn(List.of());
        when(classRepository.findByPartnerId(ROOT)).thenReturn(List.of());
        when(teacherRepository.findByRootTenantId(ROOT)).thenReturn(List.of());
        when(staffRepository.findActiveWithUserByPartnerId(ROOT)).thenReturn(List.of());
        when(leadRepository.findAllByRootScope(ROOT)).thenReturn(List.of());
        when(userRepository.findByUsernameInOrEmailIn(any(), any())).thenReturn(List.of());
        when(extRepo.findByRootPartnerIdAndSourceSystemAndEntityType(anyInt(), any(), any())).thenReturn(List.of());
        engine = new MigrationEngine(parentRepository, studentRepository, mock(StudentClassRepository.class), classRepository,
                teacherRepository, staffRepository, leadRepository, userRepository, partnerRepository,
                mock(RegistrationRequestRepository.class), mock(TuitionChargeRepository.class), extRepo,
                mock(ParentProvisioningService.class), mock(TeacherManagementService.class), mock(MoovPassKeyService.class),
                new ObjectMapper(), unlimitedStudentQuota());
    }

    private static com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator unlimitedStudentQuota() {
        var validator = mock(com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.class);
        when(validator.resolve(eq(com.moovpark.moovparkbackend.services.quota.QuotaResource.STUDENT), any()))
                .thenReturn(new com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota(
                        com.moovpark.moovparkbackend.services.quota.QuotaResource.STUDENT, "Test", -1, 0));
        return validator;
    }

    /** Một dòng hợp lệ cho từng loại dữ liệu. */
    private static Map<String, String> validRow(String entity) {
        Map<String, String> v = new LinkedHashMap<>();
        switch (entity) {
            case "STUDENT" -> { v.put("student.fullName", "Bé A"); v.put("parent.phone", "0900000001"); v.put("parent.fullName", "Phụ huynh A"); }
            case "TEACHER" -> { v.put("teacher.email", "gv@example.com"); v.put("teacher.fullName", "Giáo viên A"); }
            case "CLASS" -> v.put("class.name", "Lớp A");
            case "LEAD" -> { v.put("parent.fullName", "Phụ huynh B"); v.put("parent.phone", "0900000002"); }
            default -> throw new IllegalArgumentException(entity);
        }
        return v;
    }

    private List<MigrationRow> run(String entity, Map<String, String> values) {
        EnumMap<MigrationField, String> typed = new EnumMap<>(MigrationField.class);
        values.forEach((k, v) -> typed.put(MigrationField.fromKey(k), v));
        MigrationJob job = MigrationJob.builder().rootPartnerId(ROOT).status(MigrationJob.Status.MAPPED).sourceSystem("test").build();
        job.setId(1L);
        ParsedRow row = new ParsedRow("S", 2, MigrationEntity.valueOf(entity), typed, Map.of(), DateOrder.DMY);
        State state = engine.newState(job, false);
        engine.preloadUsernames(state, List.of(row));
        return engine.process(state, row, new Summary());
    }

    private static boolean hasError(List<MigrationRow> rows) {
        return rows.stream().anyMatch(r -> r.getStatus() == MigrationRow.Status.ERROR);
    }

    @Test
    void theValidBaselineRowsHaveNoErrors() {
        for (String entity : MigrationRequirements.BY_ENTITY.keySet()) {
            assertThat(hasError(run(entity, validRow(entity)))).as("baseline %s", entity).isFalse();
        }
    }

    @Test
    void droppingAnyRequiredGroupMakesTheEngineReportAnError() {
        for (Map.Entry<String, List<Rule>> e : MigrationRequirements.BY_ENTITY.entrySet()) {
            for (Rule rule : e.getValue()) {
                Map<String, String> values = validRow(e.getKey());
                rule.anyOf().forEach(values::remove);
                // "Nên có" (không bắt buộc): với phụ huynh MỚI vẫn bị đòi — xem test riêng bên dưới cho phụ huynh có sẵn.
                assertThat(hasError(run(e.getKey(), values)))
                        .as("%s without %s (%s)", e.getKey(), rule.id(), rule.required() ? "required" : "recommended: needed for a new parent")
                        .isTrue();
            }
        }
    }

    @Test
    void recommendedParentNameIsNotNeededWhenTheParentAlreadyExists() {
        Parent existing = Parent.builder().partnerId(ROOT).fullName("Phụ huynh Cũ").phone("0900000001").build();
        existing.setId(42);
        when(parentRepository.findByPartnerId(ROOT)).thenReturn(List.of(existing));
        Map<String, String> values = validRow("STUDENT");
        values.remove("parent.fullName");
        assertThat(hasError(run("STUDENT", values))).isFalse();
    }

    @Test
    void fieldCatalogCarriesRequirementsForTheMappingUi() {
        assertThat(MigrationRequirements.requiredFor("student.fullName")).containsExactly("STUDENT");
        assertThat(MigrationRequirements.requiredFor("parent.phone")).containsExactly("LEAD", "STUDENT");
        assertThat(MigrationRequirements.requiredFor("parent.fullName")).containsExactly("LEAD");
        assertThat(MigrationRequirements.recommendedFor("parent.fullName")).containsExactly("STUDENT");
        assertThat(MigrationRequirements.requiredFor("student.dob")).isEmpty();
    }

    @Test
    void everyRuleFieldIsARealField() {
        MigrationRequirements.BY_ENTITY.values().forEach(rules -> rules.forEach(r ->
                r.anyOf().forEach(k -> assertThat(MigrationField.fromKey(k)).as(k).isNotNull())));
    }
}
