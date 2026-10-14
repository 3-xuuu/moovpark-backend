package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.RenewalKpiResponses.KpiGroup;
import com.moovpark.moovparkbackend.dto.response.RenewalKpiResponses.KpiReport;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/**
 * KPI tái tục (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6): tỉ lệ hoàn thành và tái tục của các lớp theo khoá kết thúc trong một
 * khoảng ngày, nhóm theo lớp, giáo viên chủ nhiệm hoặc chi nhánh.
 *
 * <p>Mẫu số là học viên đã được chốt kết quả cuối khoá ({@code decided}). "Tái tục" = đề nghị giữ chỗ đã được phụ huynh nhận hoặc
 * nhân viên ghi "sẽ học tiếp" (cùng định nghĩa bảng theo dõi {@code RenewalPlanningService}).</p>
 */
@Service
@RequiredArgsConstructor
public class RenewalKpiService {

    static final int MAX_RANGE_DAYS = 366;

    private final EntityManager entityManager;
    private final PartnerRepository partnerRepository;
    private final TeacherRepository teacherRepository;

    @Transactional(readOnly = true)
    public KpiReport report(Integer rootId, Integer branchId, LocalDate from, LocalDate to, String groupBy) {
        if (from == null || to == null || to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new BusinessException("INVALID_RANGE", "Give a date range of at most one year.");
        }
        String mode = groupBy == null ? "class" : groupBy.toLowerCase(Locale.ROOT);
        if (!List.of("class", "teacher", "branch").contains(mode)) {
            throw new BusinessException("INVALID_GROUP", "groupBy must be class, teacher or branch.");
        }
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT c.id, c.class_name, c.teacher_id, c.partner_id,
                       COUNT(*) FILTER (WHERE sc.completion_result IS NOT NULL),
                       COUNT(*) FILTER (WHERE sc.completion_result = 'COMPLETED'),
                       COUNT(*) FILTER (WHERE EXISTS (SELECT 1 FROM renewal_offers o WHERE o.student_id = sc.student_id
                                                       AND o.from_class_id = c.id)),
                       COUNT(*) FILTER (WHERE EXISTS (SELECT 1 FROM renewal_offers o WHERE o.student_id = sc.student_id
                                                       AND o.from_class_id = c.id AND o.status = 'ACCEPTED')
                                          OR EXISTS (SELECT 1 FROM renewal_outcomes r WHERE r.student_id = sc.student_id
                                                       AND r.from_class_id = c.id AND r.outcome = 'CONTINUING'))
                FROM classes c
                JOIN partners p ON p.id = c.partner_id AND (p.id = :rootId OR p.parent_id = :rootId)
                JOIN student_classes sc ON sc.class_id = c.id AND sc.status = 'ACTIVE'
                WHERE c.class_mode = 'COHORT' AND c.end_date BETWEEN :from AND :to
                  AND (CAST(:branchId AS integer) IS NULL OR c.partner_id = :branchId)
                GROUP BY c.id, c.class_name, c.teacher_id, c.partner_id
                """).setParameter("rootId", rootId).setParameter("from", from).setParameter("to", to)
                .setParameter("branchId", branchId).getResultList();

        Map<String, long[]> sums = new LinkedHashMap<>();
        Map<String, String> labels = new HashMap<>();
        Map<String, Integer> classCounts = new HashMap<>();
        for (Object[] r : rows) {
            String key;
            String label;
            switch (mode) {
                case "teacher" -> {
                    Integer teacherId = r[2] == null ? null : ((Number) r[2]).intValue();
                    key = String.valueOf(teacherId);
                    label = teacherId == null ? null : teacherRepository.findById(teacherId).map(Teacher::getFullName).orElse(null);
                }
                case "branch" -> {
                    Integer partnerId = ((Number) r[3]).intValue();
                    key = String.valueOf(partnerId);
                    label = partnerRepository.findById(partnerId).map(Partner::getName).orElse(null);
                }
                default -> {
                    key = String.valueOf(((Number) r[0]).intValue());
                    label = (String) r[1];
                }
            }
            long[] s = sums.computeIfAbsent(key, k -> new long[4]);
            s[0] += ((Number) r[4]).longValue();
            s[1] += ((Number) r[5]).longValue();
            s[2] += ((Number) r[6]).longValue();
            s[3] += ((Number) r[7]).longValue();
            labels.putIfAbsent(key, label);
            classCounts.merge(key, 1, Integer::sum);
        }

        List<KpiGroup> groups = new ArrayList<>();
        long[] total = new long[4];
        for (var entry : sums.entrySet()) {
            long[] s = entry.getValue();
            for (int i = 0; i < 4; i++) total[i] += s[i];
            groups.add(group(entry.getKey().equals("null") ? null : Integer.valueOf(entry.getKey()), labels.get(entry.getKey()),
                    classCounts.get(entry.getKey()), s));
        }
        groups.sort(Comparator.comparing(KpiGroup::label, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return new KpiReport(from, to, mode, group(null, null, rows.size(), total), groups);
    }

    private static KpiGroup group(Integer id, String label, int classes, long[] s) {
        return new KpiGroup(id, label, classes, (int) s[0], (int) s[1], rate(s[1], s[0]), (int) s[2], (int) s[3], rate(s[3], s[0]));
    }

    /** Phần trăm một chữ số thập phân; null khi mẫu số 0 (chưa có học viên nào được chốt kết quả). */
    private static Double rate(long numerator, long denominator) {
        return denominator == 0 ? null : Math.round(numerator * 1000.0 / denominator) / 10.0;
    }
}
