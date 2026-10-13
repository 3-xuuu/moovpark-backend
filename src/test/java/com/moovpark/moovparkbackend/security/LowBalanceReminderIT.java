package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.services.LowBalanceReminderJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L2/L5 (migration V54): lớp liên tục còn ít buổi thì nhắc phụ huynh một lần mỗi đợt cạn.
 */
class LowBalanceReminderIT extends RoleAuditTestSupport {

    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired LowBalanceReminderJob job;

    private MoovPassKey enrolledKey(Partner root, Student student, ClassMode mode, int remaining) {
        ClassEntity clazz = classOf(root);
        clazz.setClassMode(mode);
        classRepository.save(clazz);
        enrollStudent(student, clazz);
        return keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(remaining)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
    }

    private long noticesFor(User parentUser) {
        return notificationRepository.findAll().stream()
                .filter(n -> parentUser.getId().equals(n.getRecipientUserId())).count();
    }

    @Test
    @DisplayName("L2: lớp liên tục còn ≤ 2 buổi → nhắc đúng một lần; nạp thêm rồi cạn lại thì nhắc lại")
    void remindsOncePerDepletion() {
        Partner root = rootCenter("LowBal" + uid());
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        MoovPassKey key = enrolledKey(root, studentOf(root, parent.getId()), ClassMode.ROLLING, 2);

        assertThat(job.remind()).isGreaterThanOrEqualTo(1);
        assertThat(noticesFor(parentUser)).isEqualTo(1);
        assertThat(keyRepository.findById(key.getId()).orElseThrow().getLowBalanceNotifiedAt()).isNotNull();

        job.remind();
        assertThat(noticesFor(parentUser)).as("không nhắc lại khi chưa nạp").isEqualTo(1);

        var topped = keyRepository.findById(key.getId()).orElseThrow();
        topped.setRemainingSessions(10);
        keyRepository.save(topped);
        job.remind();
        assertThat(keyRepository.findById(key.getId()).orElseThrow().getLowBalanceNotifiedAt())
                .as("đã nạp → xoá dấu").isNull();

        var drained = keyRepository.findById(key.getId()).orElseThrow();
        drained.setRemainingSessions(0);
        keyRepository.save(drained);
        job.remind();
        assertThat(noticesFor(parentUser)).as("cạn lần hai → nhắc lại").isEqualTo(2);
    }

    @Test
    @DisplayName("L2: lớp theo khoá, thẻ đã khoá và học viên đã rút không bị nhắc")
    void onlyLiveRollingEnrollmentsAreReminded() {
        Partner root = rootCenter("LowBalNo" + uid());
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();

        enrolledKey(root, studentOf(root, parent.getId()), ClassMode.COHORT, 1);
        MoovPassKey revoked = enrolledKey(root, studentOf(root, parent.getId()), ClassMode.ROLLING, 1);
        revoked.revoke("test");
        keyRepository.save(revoked);
        Student left = studentOf(root, parent.getId());
        MoovPassKey withdrawn = enrolledKey(root, left, ClassMode.ROLLING, 1);
        var sc = studentClassRepository.findByStudentIdAndClassId(left.getId(), withdrawn.getClassId()).orElseThrow();
        sc.withdraw("left");
        studentClassRepository.save(sc);

        job.remind();

        assertThat(noticesFor(parentUser)).isZero();
    }
}
