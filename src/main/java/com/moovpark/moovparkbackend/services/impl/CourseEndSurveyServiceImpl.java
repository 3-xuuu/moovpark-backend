package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.CourseEndSurveyService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class CourseEndSurveyServiceImpl implements CourseEndSurveyService {

    /** Lớp đóng trong 7 ngày gần nhất mới gửi — job lỡ 1 ngày vẫn bắt kịp, lớp đóng từ lâu không bị làm phiền. */
    static final int LOOKBACK_DAYS = 7;
    /** Mở 14 ngày: đủ cho phụ huynh bận, đủ ngắn để câu trả lời còn gắn với trải nghiệm vừa qua. */
    static final int OPEN_DAYS = 14;
    private static final int MAX_COMMENT = 1000;
    private static final Set<String> INTENTS = Set.of("YES", "MAYBE", "NO");

    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public int sendForRecentlyClosedClasses(LocalDateTime now) {
        entityManager.createNativeQuery("""
                UPDATE course_end_surveys SET status = 'EXPIRED'
                WHERE status = 'PENDING' AND expires_at < :now
                """).setParameter("now", now).executeUpdate();

        // ON CONFLICT DO NOTHING + RETURNING: chỉ dòng MỚI được trả về → chạy lại job (hoặc 2 instance)
        // không gửi notification lặp. Chỉ phụ huynh có tài khoản (user_id) mới trả lời được.
        @SuppressWarnings("unchecked")
        List<Object[]> created = entityManager.createNativeQuery("""
                INSERT INTO course_end_surveys(root_tenant_id, branch_id, class_id, student_id, parent_id, sent_at, expires_at)
                SELECT CASE WHEN p.parent_id IS NULL THEN p.id ELSE p.parent_id END,
                       CASE WHEN p.parent_id IS NULL THEN NULL ELSE p.id END,
                       c.id, st.id, par.id, :now, :expiresAt
                FROM classes c
                JOIN partners p ON p.id = c.partner_id
                JOIN student_classes sc ON sc.class_id = c.id AND sc.is_withdrawn = FALSE
                JOIN students st ON st.id = sc.student_id
                JOIN parents par ON par.id = st.parent_id AND par.user_id IS NOT NULL
                WHERE (c.closed_at IS NOT NULL AND c.closed_at >= :since AND c.closed_at <= :now)
                   -- L4/B14: lớp theo khoá gửi khảo sát theo NGÀY KẾT THÚC THẬT, không chờ ai bấm đóng lớp.
                   OR (c.class_mode = 'COHORT' AND c.end_date IS NOT NULL
                       AND c.end_date >= CAST(:since AS date) AND c.end_date < CAST(:now AS date))
                ON CONFLICT (class_id, student_id) DO NOTHING
                RETURNING root_tenant_id, parent_id, class_id
                """)
                .setParameter("now", now).setParameter("since", now.minusDays(LOOKBACK_DAYS))
                .setParameter("expiresAt", now.plusDays(OPEN_DAYS)).getResultList();
        for (Object[] row : created) notifyParent(((Number) row[0]).intValue(), ((Number) row[1]).intValue(), ((Number) row[2]).intValue());
        return created.size();
    }

    private void notifyParent(Integer rootId, Integer parentId, Integer classId) {
        try {
            Object[] row = (Object[]) entityManager.createNativeQuery("""
                    SELECT par.user_id, c.class_name FROM parents par, classes c WHERE par.id = :parentId AND c.id = :classId
                    """).setParameter("parentId", parentId).setParameter("classId", classId).getSingleResult();
            String lang = tenantLanguageService.uiLangFor(rootId);
            notificationService.notifyParentUser(rootId, ((Number) row[0]).intValue(),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.COURSE_SURVEY_TITLE),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.COURSE_SURVEY_BODY, String.valueOf(row[1])),
                    // Family app không định tuyến theo URL; thẻ khảo sát trên trang chủ là lối vào.
                    null);
        } catch (Exception error) {
            // Không gửi được thông báo vẫn giữ khảo sát: phụ huynh còn thấy thẻ khảo sát trong app.
            log.warn("Course-end survey notification failed (parent {}, class {}): {}", parentId, classId, error.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingSurvey> pendingForParent(Integer parentId, LocalDateTime now) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT s.id, s.class_id, c.class_name, s.student_id, st.full_name, s.sent_at, s.expires_at
                FROM course_end_surveys s
                JOIN classes c ON c.id = s.class_id
                JOIN students st ON st.id = s.student_id
                WHERE s.parent_id = :parentId AND s.status = 'PENDING' AND s.expires_at >= :now
                ORDER BY s.sent_at DESC, s.id
                """).setParameter("parentId", parentId).setParameter("now", now).getResultList();
        return rows.stream().map(this::toPending).toList();
    }

    @Override
    @Transactional
    public PendingSurvey answer(Integer surveyId, Integer parentId, Answer answer, LocalDateTime now) {
        validate(answer);
        String comment = answer.comment() == null || answer.comment().isBlank() ? null : answer.comment().strip();
        // Điều kiện sở hữu + PENDING + chưa hết hạn nằm ngay trong UPDATE: trả lời 2 lần hoặc trả lời
        // khảo sát của người khác đều không cập nhật dòng nào → không có cửa sổ race giữa check và ghi.
        int updated = entityManager.createNativeQuery("""
                UPDATE course_end_surveys
                SET status = 'ANSWERED', overall_rating = :overall, teacher_rating = :teacher,
                    continue_intent = :intent, comment = :comment, answered_at = :now
                WHERE id = :id AND parent_id = :parentId AND status = 'PENDING' AND expires_at >= :now
                """)
                .setParameter("overall", answer.overallRating()).setParameter("teacher", answer.teacherRating())
                .setParameter("intent", answer.continueIntent()).setParameter("comment", comment)
                .setParameter("now", now).setParameter("id", surveyId).setParameter("parentId", parentId)
                .executeUpdate();
        if (updated == 0) {
            Number owned = (Number) entityManager.createNativeQuery(
                            "SELECT COUNT(*) FROM course_end_surveys WHERE id = :id AND parent_id = :parentId")
                    .setParameter("id", surveyId).setParameter("parentId", parentId).getSingleResult();
            if (owned.intValue() == 0) throw new ResourceNotFoundException("Survey not found.");
            throw new BusinessException("SURVEY_CLOSED", "This survey has already been answered or has expired.");
        }
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                SELECT s.id, s.class_id, c.class_name, s.student_id, st.full_name, s.sent_at, s.expires_at
                FROM course_end_surveys s JOIN classes c ON c.id = s.class_id JOIN students st ON st.id = s.student_id
                WHERE s.id = :id
                """).setParameter("id", surveyId).getSingleResult();
        PendingSurvey result = toPending(row);
        followUp(surveyId, result, answer.continueIntent(), comment);
        return result;
    }

    /**
     * B16: câu trả lời khảo sát phải sinh việc, không chỉ nằm trong bảng. YES / MAYBE → báo SALES gọi lại để chốt (chủ trung tâm
     * luôn nhận). NO → ghi sẵn kết quả tái tục "không học tiếp" kèm lý do phụ huynh viết, trừ khi nhân viên đã ghi trước
     * (ON CONFLICT DO NOTHING). Lỗi ở đây không được làm mất câu trả lời đã lưu.
     */
    private void followUp(Integer surveyId, PendingSurvey survey, String intent, String comment) {
        try {
            Number rootId = (Number) entityManager.createNativeQuery("SELECT root_tenant_id FROM course_end_surveys WHERE id = :id")
                    .setParameter("id", surveyId).getSingleResult();
            if ("NO".equals(intent)) {
                entityManager.createNativeQuery("""
                        INSERT INTO renewal_outcomes(root_tenant_id, student_id, from_class_id, outcome, reason, updated_at)
                        VALUES (:root, :student, :class, 'NOT_CONTINUING', :reason, NOW())
                        ON CONFLICT (student_id, from_class_id) DO NOTHING
                        """).setParameter("root", rootId.intValue()).setParameter("student", survey.studentId())
                        .setParameter("class", survey.classId())
                        .setParameter("reason", comment == null ? null : comment.substring(0, Math.min(comment.length(), 500)))
                        .executeUpdate();
                return;
            }
            String subject = survey.studentName() + " — " + survey.className();
            notificationService.notifyStaffRole(rootId.intValue(), StaffRole.SALES, StaffNotice.RENEWAL_FOLLOW_UP, subject,
                    "/admin/classes");
        } catch (Exception error) {
            log.warn("Course-end survey follow-up failed (survey {}): {}", surveyId, error.getMessage());
        }
    }

    private void validate(Answer answer) {
        if (answer == null || !rating(answer.overallRating()) || !rating(answer.teacherRating())) {
            throw new BusinessException("Ratings must be between 1 and 5.");
        }
        if (answer.continueIntent() == null || !INTENTS.contains(answer.continueIntent())) {
            throw new BusinessException("Continue intent must be YES, MAYBE or NO.");
        }
        if (answer.comment() != null && answer.comment().length() > MAX_COMMENT) {
            throw new BusinessException("Comment is too long.");
        }
    }

    private static boolean rating(Integer value) {
        return value != null && value >= 1 && value <= 5;
    }

    private PendingSurvey toPending(Object[] row) {
        return new PendingSurvey(((Number) row[0]).intValue(), ((Number) row[1]).intValue(), (String) row[2],
                ((Number) row[3]).intValue(), (String) row[4], toDateTime(row[5]), toDateTime(row[6]));
    }

    private static LocalDateTime toDateTime(Object value) {
        if (value instanceof Timestamp ts) return ts.toLocalDateTime();
        if (value instanceof LocalDateTime dateTime) return dateTime;
        return value == null ? null : LocalDateTime.parse(value.toString().replace(' ', 'T'));
    }
}
