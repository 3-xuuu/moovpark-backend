package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md B11: lead vừa chốt tạo học viên "chờ ghi danh" (không ăn quota). Phụ huynh của học
 * viên đó PHẢI đăng nhập được app để trả học phí — cổng đăng nhập trước đây chỉ mở cho con "đang học".
 */
class ParentLoginStudentStatusIT extends RoleAuditTestSupport {

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @org.springframework.beans.factory.annotation.Autowired
    com.moovpark.moovparkbackend.repositories.EnrollmentExitRepository enrollmentExitRepository;

    private String login(User parentUser) throws Exception {
        return body(mockMvc.perform(post("/api/auth/app/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + parentUser.getUsername() + "\",\"password\":\"x\",\"clientType\":\"Parent\"}"))
                .andReturn());
    }

    private User parentWithChild(Partner root, String childStatus) {
        User parentUser = parentOf(root);
        // Fixture dùng mật khẩu {noop}; đăng nhập thật đối chiếu bằng PasswordEncoder của ứng dụng.
        parentUser.setPassword(passwordEncoder.encode("x"));
        userRepository.save(parentUser);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student child = studentOf(root, parent.getId());
        child.setStatus(childStatus);
        studentRepository.save(child);
        return parentUser;
    }

    @Test
    @DisplayName("B11: con 'chờ ghi danh' → phụ huynh đăng nhập được để trả học phí")
    void parentOfAPendingStudentCanLogIn() throws Exception {
        Partner root = rootCenter("LoginPending");

        String response = login(parentWithChild(root, StudentStatus.PENDING_ENROLLMENT));

        assertThat(response).contains("\"success\":true");
    }

    @Test
    @DisplayName("Con đang học → đăng nhập được (hành vi cũ giữ nguyên)")
    void parentOfAStudyingStudentCanLogIn() throws Exception {
        Partner root = rootCenter("LoginStudying");

        assertThat(login(parentWithChild(root, StudentStatus.CURRENTLY_STUDYING))).contains("\"success\":true");
    }

    @Test
    @DisplayName("Con đã nghỉ / đã học xong → vẫn bị chặn như cũ (mở cho họ là quyết định của đợt tái tục)")
    void parentOfAFormerStudentIsStillBlocked() throws Exception {
        Partner root = rootCenter("LoginFormer");

        for (String status : new String[] {StudentStatus.NO_LONGER_STUDYING, StudentStatus.FINISH}) {
            String response = login(parentWithChild(root, status));
            assertThat(response).as(status).contains("NO_ACTIVE_STUDENTS");
        }
    }

    @Test
    @DisplayName("L5: con đã học xong nhưng có kết quả cuối khoá hoặc đề nghị tái tục còn hạn → phụ huynh đăng nhập được")
    void parentOfAFormerStudentWithResultOrOfferCanLogIn() throws Exception {
        Partner root = rootCenter("LoginAlumni" + uid());

        User withResult = parentWithChild(root, StudentStatus.FINISH);
        Parent parent = parentRepository.findAll().stream().filter(p -> withResult.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student child = studentRepository.findAll().stream().filter(st -> parent.getId().equals(st.getParentId())).findFirst().orElseThrow();
        var clazz = classOf(root);
        enrollStudent(child, clazz);
        assertThat(login(withResult)).as("no result yet").contains("NO_ACTIVE_STUDENTS");

        var enrollment = studentClassRepository.findByStudentIdAndClassId(child.getId(), clazz.getId()).orElseThrow();
        enrollment.setCompletionResult(com.moovpark.moovparkbackend.models.enums.CompletionResult.COMPLETED);
        studentClassRepository.save(enrollment);
        assertThat(login(withResult)).contains("\"success\":true");
    }

    private Student childOf(User parentUser) {
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        return studentRepository.findAll().stream().filter(st -> parent.getId().equals(st.getParentId())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Con đang bảo lưu → phụ huynh đăng nhập được để theo dõi và quay lại lớp")
    void parentOfAFrozenStudentCanLogIn() throws Exception {
        Partner root = rootCenter("LoginFrozen" + uid());
        User parentUser = parentWithChild(root, StudentStatus.TEMPORARILY_SUSPENDED);
        Student child = childOf(parentUser);
        var clazz = classOf(root);
        enrollStudent(child, clazz);
        assertThat(login(parentUser)).as("enrolled but not frozen").contains("NO_ACTIVE_STUDENTS");

        var enrollment = studentClassRepository.findByStudentIdAndClassId(child.getId(), clazz.getId()).orElseThrow();
        enrollment.freeze(java.time.LocalDate.now().plusDays(30), "ill");
        studentClassRepository.save(enrollment);

        assertThat(login(parentUser)).contains("\"success\":true");
    }

    @Test
    @DisplayName("Con rút lớp và được cộng tín dụng học phí → phụ huynh đăng nhập được để dùng tín dụng")
    void parentWhoReceivedWithdrawalCreditCanLogIn() throws Exception {
        assertCreditKeepsParentLoggedIn(com.moovpark.moovparkbackend.models.enums.ExitOutcome.TUITION_CREDIT);
    }

    @Test
    @DisplayName("Tín dụng ví cũ (WALLET_CREDIT) vẫn cho phụ huynh đăng nhập")
    void parentWhoReceivedLegacyWalletCreditCanLogIn() throws Exception {
        assertCreditKeepsParentLoggedIn(com.moovpark.moovparkbackend.models.enums.ExitOutcome.WALLET_CREDIT);
    }

    /**
     * Huỷ lớp (CENTER_CANCELLED) không còn tự cấp tín dụng từ V100 (trigger guard_cancellation_exit chặn), nên ca này dùng
     * rút lớp thường: đó là đường vẫn tạo exit có tín dụng.
     */
    private void assertCreditKeepsParentLoggedIn(com.moovpark.moovparkbackend.models.enums.ExitOutcome outcome) throws Exception {
        Partner root = rootCenter("LoginCredit" + uid());
        User parentUser = parentWithChild(root, StudentStatus.NO_LONGER_STUDYING);
        Student child = childOf(parentUser);
        var clazz = classOf(root);
        assertThat(login(parentUser)).as("no credit yet").contains("NO_ACTIVE_STUDENTS");

        enrollmentExitRepository.save(com.moovpark.moovparkbackend.models.EnrollmentExit.builder()
                .partnerId(root.getId()).studentId(child.getId()).classId(clazz.getId())
                .exitType(com.moovpark.moovparkbackend.models.enums.EnrollmentExitType.WITHDRAWN)
                .outcome(outcome)
                .paidAmount(java.math.BigDecimal.TEN).suggestedAmount(java.math.BigDecimal.TEN)
                .amountReturned(java.math.BigDecimal.TEN).reason("Withdrawal with credit").build());

        assertThat(login(parentUser)).contains("\"success\":true");
    }
}
