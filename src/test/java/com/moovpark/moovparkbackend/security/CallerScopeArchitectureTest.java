package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * ROLE-AUDIT P1-3 — khoá bằng TEST, không chỉ bằng quy ước, việc "phạm vi của caller
 * chỉ được suy qua {@code CallerContextService}". Trước Đợt E MỤC 3, 4 controller
 * ({@code AuthController}, {@code PartnerController}, {@code ChatController},
 * {@code TeacherAssignmentController}) tự gọi thẳng
 * {@code partnerRepository.findByUserId}/{@code staffRepository.findByUserId} để tự
 * suy "người gọi là ai" — đúng loại resolver tự viết rải rác mà
 * {@code CallerContextService} được tạo ra để thay thế (xem javadoc class đó). Đã
 * chuyển cả 4 sang {@code CallerContextService.resolve(user)} (docs/security/
 * ROLE-FIX-LOG.md Đợt E MỤC 3) — rule này CHẶN việc thêm resolver tự viết mới trong
 * tương lai, thay vì chỉ dựa vào review.
 *
 * <p>KHÔNG cấm {@code findById}/{@code findByParentId}/{@code existsByIdAndParentId}...
 * — chỉ 2 method {@code findByUserId} cụ thể (đúng 2 method có nghĩa "tự suy user hiện
 * tại là ai", khác hẳn "tra 1 bản ghi theo id đã biết").</p>
 *
 * <p>{@code CallerContextService} chính nó ĐƯỢC PHÉP gọi 2 method này (nó chính là nơi
 * duy nhất được uỷ quyền làm việc đó) — rule chỉ áp cho package {@code ..controllers..}.</p>
 */
class CallerScopeArchitectureTest {

    private static final JavaClasses APP_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.moovpark.moovparkbackend");

    @Test
    void controllersMustNotResolveCallerScopeThemselves() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..controllers..")
                .should().callMethod(PartnerRepository.class, "findByUserId", Integer.class)
                .orShould().callMethod(StaffRepository.class, "findByUserId", Integer.class)
                .because("Phạm vi dữ liệu chỉ được suy từ CallerContextService (fail-closed) — "
                        + "không tự viết resolver mới trong controller (ROLE-AUDIT P1-3).");

        rule.check(APP_CLASSES);
    }
}
