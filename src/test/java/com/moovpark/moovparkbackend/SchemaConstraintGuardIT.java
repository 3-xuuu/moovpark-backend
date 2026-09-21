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

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Canh giữ schema thật (V0 + V1) — không kiểm nghiệp vụ, chỉ kiểm các ràng buộc DB mà
 * {@code ddl-auto: create} (Hibernate tự sinh) không có nhưng schema thật CÓ:
 * {@code UNIQUE(users.email_hash)}, {@code UNIQUE(users.username_hash)} (V1, xem
 * docs/ROLE-FIX-LOG.md mục "vấn đề email/username trùng") và 1 trong 71 FK chỉ tồn
 * tại ở prod trước đây (V0, xem "TICKET V0 baseline", mục #9 #12).
 *
 * <p>UNIQUE nằm trên cột {@code *_hash} (HMAC-SHA256 xác định), KHÔNG phải cột
 * {@code email}/{@code username} thô — cột thô mã hoá AES-256-GCM với IV ngẫu nhiên
 * mỗi lần ghi, nên UNIQUE trên đó (bản V0 cũ) không hề chặn được trùng thật; V1 đã bỏ
 * UNIQUE vô dụng đó và chuyển sang cột hash. Test dưới đây chỉ có ý nghĩa khi
 * {@code app.crypto.pii-key}/{@code app.crypto.pii-index-key} đã cấu hình trong
 * {@code application-test.yml} (nếu không, {@code EncryptedStringConverter} fail-open
 * lưu plaintext — 2 email trùng vẫn ra 2 hash giống nhau nên test này vẫn đúng ngẫu
 * nhiên, nhưng không còn đi qua đúng nhánh mã hoá thật của prod).
 *
 * <p>Nếu ai đó trả {@code application-test.yml} về {@code ddl-auto: create} — các test
 * canh UNIQUE/FK ĐỎ NGAY (Hibernate tự sinh không biết các ràng buộc này — không có
 * annotation JPA tương ứng). Đã chứng minh (xem lịch sử commit): đổi tạm về
 * {@code create} → đỏ; trả lại {@code validate} → xanh.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class SchemaConstraintGuardIT {

    @Autowired UserRepository userRepository;
    @Autowired AcademyCertificateRepository academyCertificateRepository;

    @Test
    @DisplayName("UNIQUE(users.email_hash): 2 user cùng email → DB từ chối bản ghi thứ hai")
    void duplicateEmailRejectedByDatabase() {
        String sharedEmail = "guard-" + UUID.randomUUID() + "@schema-guard.test";

        User first = baseUser("guard-user-a-" + UUID.randomUUID(), sharedEmail);
        userRepository.saveAndFlush(first);

        User second = baseUser("guard-user-b-" + UUID.randomUUID(), sharedEmail);
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(second),
                "Schema thật (V1) có UNIQUE(users.email_hash) — DB phải từ chối email trùng. "
                        + "Đỏ ở đây nghĩa là test đang chạy trên schema Hibernate tự sinh "
                        + "(ddl-auto:create), không phải schema thật.");
    }

    @Test
    @DisplayName("UNIQUE(users.username_hash): 2 user cùng username → DB từ chối bản ghi thứ hai")
    void duplicateUsernameRejectedByDatabase() {
        String sharedUsername = "guard-shared-" + UUID.randomUUID();

        User first = baseUser(sharedUsername, "guard-a-" + UUID.randomUUID() + "@schema-guard.test");
        userRepository.saveAndFlush(first);

        User second = baseUser(sharedUsername, "guard-b-" + UUID.randomUUID() + "@schema-guard.test");
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(second),
                "Schema thật (V1) có UNIQUE(users.username_hash) — DB phải từ chối username trùng.");
    }

    @Test
    @DisplayName("Chuẩn hoá: 'AN-xxx@GMAIL.com' và '  an-xxx@gmail.com  ' cùng chuẩn hoá về một giá trị → bị chặn trùng")
    void normalizedEmailVariantsRejectedAsDuplicate() {
        String core = "norm-" + UUID.randomUUID().toString().substring(0, 8) + "@gmail.com";
        String upperNoTrim = core.toUpperCase();       // "NORM-XXXX@GMAIL.COM"
        String lowerWithSpaces = "  " + core + "  ";   // "  norm-xxxx@gmail.com  "

        User first = baseUser("guard-norm-a-" + UUID.randomUUID(), upperNoTrim);
        userRepository.saveAndFlush(first);

        User second = baseUser("guard-norm-b-" + UUID.randomUUID(), lowerWithSpaces);
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(second),
                "IdentityBlindIndex.normalize (trim + lowercase Locale.ROOT) phải coi "
                        + "'" + upperNoTrim + "' và '" + lowerWithSpaces + "' là CÙNG một email — "
                        + "hash phải trùng nhau, DB phải chặn bản ghi thứ hai.");
    }

    @Test
    @DisplayName("2 luồng cùng tạo user với email giống nhau (race) → đúng 1 thành công, DB chỉ còn 1 dòng")
    void concurrentDuplicateEmailOnlyOneSucceeds() throws InterruptedException {
        String sharedEmail = "race-" + UUID.randomUUID() + "@schema-guard.test";
        int threadCount = 2;

        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch go = new CountDownLatch(1);

        List<Future<Boolean>> outcomes = IntStream.range(0, threadCount)
                .mapToObj(i -> pool.submit(() -> {
                    User candidate = baseUser("race-user-" + i + "-" + UUID.randomUUID(), sharedEmail);
                    ready.countDown();
                    go.await(); // cả 2 luồng cùng xuất phát, tối đa hoá cơ hội đụng nhau thật
                    try {
                        userRepository.saveAndFlush(candidate);
                        return true; // thành công
                    } catch (DataIntegrityViolationException e) {
                        return false; // bị DB chặn — kết quả mong đợi cho 1 trong 2 luồng
                    }
                }))
                .collect(Collectors.toList());

        ready.await(10, TimeUnit.SECONDS);
        go.countDown();

        long successCount = outcomes.stream().mapToLong(f -> {
            try {
                return f.get(15, TimeUnit.SECONDS) ? 1 : 0;
            } catch (Exception e) {
                // Bất kỳ exception nào KHÁC DataIntegrityViolationException (đã bắt riêng ở trên)
                // là lỗi thật của test/ứng dụng — không được nuốt thành "thất bại hợp lệ".
                fail("Luồng tạo user ném lỗi không mong đợi: " + e, e);
                return 0;
            }
        }).sum();
        pool.shutdown();

        assertEquals(1, successCount,
                "Đúng 1 trong " + threadCount + " luồng phải tạo user thành công khi cùng email — "
                        + "UNIQUE(users.email_hash) phải trọng tài đúng, không cho cả 2 cùng qua.");

        long rowsInDb = userRepository.count();
        List<User> matching = userRepository.findAll().stream()
                .filter(u -> sharedEmail.equalsIgnoreCase(u.getEmail()) || sharedEmail.equals(u.getEmail()))
                .toList();
        assertEquals(1, matching.size(),
                "DB phải chỉ còn ĐÚNG 1 dòng với email này sau race (tổng " + rowsInDb + " user trong context test).");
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
