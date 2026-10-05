package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Đánh giá giáo viên: phụ huynh thấy giáo viên theo lịch từng buổi (kể cả dạy thay), nên BE phải nhận giáo viên được
 * xếp dạy một buổi của lớp bé học — không chỉ giáo viên chủ nhiệm lớp.
 */
class ReviewSubstituteTeacherIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("Phụ huynh đánh giá được giáo viên dạy thay một buổi của lớp; giáo viên không dạy lớp thì không")
    void substituteTeacherCanBeReviewed() throws Exception {
        Partner center = rootCenter("ReviewSub");
        User parent = parentOf(center);
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        Student student = studentOf(center, parentId);
        ClassEntity clazz = classOf(center);
        enrollStudent(student, clazz);

        Integer substitute = teacherIdOf(teacherOf(center));
        Integer stranger = teacherIdOf(teacherOf(center));
        scheduleOf(clazz, substitute, center.getId());   // buổi dạy thay: GV không phải chủ nhiệm lớp

        mockMvc.perform(post("/api/app/reviews").header("Authorization", bearer(parent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(parentId, student.getId(), substitute, center.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetLabel").exists());

        mockMvc.perform(post("/api/app/reviews").header("Authorization", bearer(parent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(parentId, student.getId(), stranger, center.getId())))
                .andExpect(status().isBadRequest());
    }

    private static String body(Integer parentId, Integer studentId, Integer teacherId, Integer partnerId) {
        return "{\"parentId\":" + parentId + ",\"studentId\":" + studentId + ",\"targetType\":\"TEACHER\",\"targetId\":"
                + teacherId + ",\"rating\":5,\"comment\":\"Cô dạy thay rất hay\",\"partnerId\":" + partnerId + "}";
    }
}
