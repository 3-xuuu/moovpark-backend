package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver.LearnerAudience;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Luật vào khoá — phần quyết định ai được cấp chứng chỉ.
 *
 * <p>Chỉ dựng {@code LearnerAudience} bằng tay, không đụng repository: các nhánh
 * cần chốt ở đây là luật thuần trên cặp {@code (accessMode, audienceRoles)} và tập
 * vai trò của người học. Phần dò hồ sơ đã có luồng tích hợp che, còn phần luật này
 * là chỗ một dòng sửa nhầm sẽ mở toang tài liệu nội bộ mà không ai thấy.</p>
 */
class AcademyAudienceResolverTest {

    private final AcademyAudienceResolver resolver = new AcademyAudienceResolver(null, null, null, null, null, null);

    private static AcademyCourse course(AcademyAccessMode mode, String roles) {
        AcademyCourse c = new AcademyCourse();
        c.setSlug("khoa-test");
        c.setAccessMode(mode);
        c.setAudienceRoles(roles);
        return c;
    }

    private static LearnerAudience staff(String... roles) {
        return new LearnerAudience(Set.of(roles), 1, PartnerType.CENTER,
                PlanType.PROFESSIONAL, Set.of(), Set.of(), true, false);
    }

    private static LearnerAudience parent() {
        return new LearnerAudience(Set.of("PARENT"), null, null, null, Set.of(), Set.of(), false, false);
    }

    @Test
    @DisplayName("ROLE_LOCKED: khớp một vai trò là đủ, không cần khớp hết")
    void roleLockedAllowsAnyMatchingRole() {
        AcademyCourse c = course(AcademyAccessMode.ROLE_LOCKED, "SALES,RECEPTION");

        assertThat(resolver.canAccess(c, staff("RECEPTION"))).isTrue();
        // Người kiêm nhiệm: chỉ một trong hai vai trò nằm trong danh sách.
        assertThat(resolver.canAccess(c, staff("TEACHER", "SALES"))).isTrue();
    }

    @Test
    @DisplayName("ROLE_LOCKED: vai trò ngoài danh sách bị chặn — đây là ca hồi quy chính")
    void roleLockedBlocksOutsiders() {
        AcademyCourse c = course(AcademyAccessMode.ROLE_LOCKED, "SALES");

        // Trước khi có access_mode, lễ tân gõ thẳng URL vẫn học xong và nhận chứng chỉ Sales.
        assertThat(resolver.canAccess(c, staff("RECEPTION"))).isFalse();
        assertThat(resolver.canAccess(c, parent())).isFalse();
    }

    @Test
    @DisplayName("ROLE_LOCKED không khai vai trò nào thì không ai vào — fail đóng, không fail mở")
    void roleLockedWithoutRolesBlocksEveryone() {
        assertThat(resolver.canAccess(course(AcademyAccessMode.ROLE_LOCKED, null), staff("CENTER"))).isFalse();
        assertThat(resolver.canAccess(course(AcademyAccessMode.ROLE_LOCKED, "  "), staff("CENTER"))).isFalse();
    }

    @Test
    @DisplayName("OPEN: nhân sự vào được kể cả khi khoá khai vai trò khác")
    void openStaysOpenForInternalStaff() {
        AcademyCourse c = course(AcademyAccessMode.OPEN, "SALES");
        assertThat(resolver.canAccess(c, staff("RECEPTION"))).isTrue();
    }

    @Test
    @DisplayName("OPEN vẫn giữ rào cũ: phụ huynh chỉ vào khoá có khai PARENT")
    void openStillShieldsInternalDocsFromParents() {
        assertThat(resolver.canAccess(course(AcademyAccessMode.OPEN, "SALES"), parent())).isFalse();
        assertThat(resolver.canAccess(course(AcademyAccessMode.OPEN, "PARENT,TEACHER"), parent())).isTrue();
        // Khoá không khai vai trò nào = dành cho tất cả, kể cả phụ huynh.
        assertThat(resolver.canAccess(course(AcademyAccessMode.OPEN, null), parent())).isTrue();
    }

    @Test
    @DisplayName("SYSTEM_ADMIN xem trước được mọi khoá dù không có hồ sơ vai trò nào")
    void systemAdminBypassesRoleGate() {
        LearnerAudience admin = new LearnerAudience(Set.of(), null, null, null, Set.of(), Set.of(), false, true);
        assertThat(resolver.canAccess(course(AcademyAccessMode.ROLE_LOCKED, "SALES"), admin)).isTrue();
    }

    @Test
    @DisplayName("So khớp vai trò không phân biệt hoa thường và bỏ khoảng trắng thừa")
    void roleMatchingIsLenientOnFormatting() {
        AcademyCourse c = course(AcademyAccessMode.ROLE_LOCKED, " sales , reception ");
        assertThat(resolver.canAccess(c, staff("SALES"))).isTrue();
    }

    @Test
    @DisplayName("canAccess=false nghĩa là 'hiện nhưng khoá', không phải 'giấu'")
    void deniedCourseIsStillVisibleAsLocked() {
        // Hợp đồng với AcademyLearnerServiceImpl: cùng một false vừa dùng để dựng cờ
        // locked ở danh sách, vừa dùng để chặn ở getLesson/enroll/complete. Ai đổi
        // canAccess thành "ẩn khỏi danh sách" sẽ làm hỏng một trong hai chỗ.
        AcademyCourse c = course(AcademyAccessMode.ROLE_LOCKED, "SALES");
        assertThat(resolver.canAccess(c, staff("RECEPTION"))).isFalse();
        // Khoá vẫn phải đọc được metadata để render card khoá — không ném exception.
        assertThat(c.getAudienceRoles()).isEqualTo("SALES");
    }

    @Test
    @DisplayName("Đường ghi: không cho lưu khoá ROLE_LOCKED mà bỏ trống vai trò")
    void authoringRejectsLockedCourseWithoutRoles() {
        assertThatThrownBy(() ->
                AcademyAudienceResolver.validateAuthoring(AcademyAccessMode.ROLE_LOCKED, ""))
                .isInstanceOf(BusinessException.class);

        assertThatCode(() ->
                AcademyAudienceResolver.validateAuthoring(AcademyAccessMode.ROLE_LOCKED, "SALES"))
                .doesNotThrowAnyException();
        assertThatCode(() ->
                AcademyAudienceResolver.validateAuthoring(AcademyAccessMode.OPEN, null))
                .doesNotThrowAnyException();
    }
}
