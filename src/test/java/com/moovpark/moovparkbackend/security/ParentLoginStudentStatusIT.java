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
}
