package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.models.AcademyCertificate;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AcademyCertificateRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Canh giữ schema thật (V0) — không kiểm nghiệp vụ, chỉ kiểm hai ràng buộc DB mà
 * {@code ddl-auto: create} (Hibernate tự sinh) từng KHÔNG có nhưng schema thật (V0,
 * pg_dump từ prod) CÓ: {@code UNIQUE(users.email)} và 1 trong 71 FK chỉ tồn tại ở
 * prod trước đây (xem "TICKET V0 baseline" trong docs/ROLE-FIX-LOG.md, mục #9 #12).
 *
 * <p>Nếu ai đó (vô tình hay cố ý) trả {@code application-test.yml} về
 * {@code ddl-auto: create} — hai test này ĐỎ NGAY, vì Hibernate tự sinh không biết
 * hai ràng buộc này (không có annotation JPA tương ứng cho FK, và UNIQUE cột
 * {@code email} thực tế "vô hiệu" trên prod do mã hoá random IV nhưng entity không
 * khai báo {@code unique = true} nên Hibernate cũng không tự tạo được dù muốn — chỉ
 * Flyway/V0 mới có). Đã chứng minh bằng cách đổi tạm về {@code create}: cả hai ĐỎ
 * (không có exception), rồi trả lại {@code validate}: cả hai XANH.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class SchemaConstraintGuardIT {

    @Autowired UserRepository userRepository;
    @Autowired AcademyCertificateRepository academyCertificateRepository;

    @Test
    @DisplayName("UNIQUE(users.email): 2 user cùng email → DB từ chối bản ghi thứ hai")
    void duplicateEmailRejectedByDatabase() {
        String sharedEmail = "guard-" + UUID.randomUUID() + "@schema-guard.test";

        User first = baseUser("guard-user-a-" + UUID.randomUUID(), sharedEmail);
        userRepository.saveAndFlush(first);

        User second = baseUser("guard-user-b-" + UUID.randomUUID(), sharedEmail);
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(second),
                "Schema thật (V0) có UNIQUE(users.email) — DB phải từ chối email trùng. "
                        + "Đỏ ở đây nghĩa là test đang chạy trên schema Hibernate tự sinh "
                        + "(ddl-auto:create), không phải schema thật.");
    }

    @Test
    @DisplayName("FK academy_certificates.course_id → academy_courses.id: course_id không tồn tại → DB từ chối")
    void foreignKeyToNonExistentCourseRejectedByDatabase() {
        AcademyCertificate orphan = AcademyCertificate.builder()
                .enrollmentId(900_000_000 + (int) (Math.random() * 1_000_000))
                .userId(1)
                .courseId(999_999_999) // DB trống mỗi context test — id này chắc chắn không tồn tại.
                // varchar(40) — giữ ngắn, tránh đụng constraint length (không phải cái đang kiểm).
                .certificateNo("SG-" + UUID.randomUUID().toString().substring(0, 8))
                .build();

        assertThrows(DataIntegrityViolationException.class,
                () -> academyCertificateRepository.saveAndFlush(orphan),
                "Schema thật (V0) có FK academy_certificates.course_id -> academy_courses.id "
                        + "(1 trong 71 FK chỉ tồn tại ở prod, entity không khai báo @ManyToOne) — "
                        + "DB phải từ chối course_id không tồn tại. Đỏ ở đây nghĩa là test đang "
                        + "chạy trên schema Hibernate tự sinh (ddl-auto:create), không phải schema thật.");
    }

    private User baseUser(String username, String email) {
        return User.builder()
                .username(username)
                .email(email)
                .password("{noop}schema-guard")
                .fullName("Schema Guard")
                .isActive(true)
                .roles(Set.of(UserRole.PARENT))
                .build();
    }
}
