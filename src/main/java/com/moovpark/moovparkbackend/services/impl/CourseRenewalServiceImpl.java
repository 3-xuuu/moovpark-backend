package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.CourseRenewalService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Gợi ý khóa tiếp theo cho lớp sắp kết thúc — AI_INSIGHTS_PROPOSAL §3 "cuối khoá (tái ghi danh)".
 *
 * <p>Cùng luật lọc với ứng viên khóa của hồ sơ phát triển (C3): đúng tuổi, chưa học, đã xong
 * khóa tiên quyết, có lớp đang mở còn chỗ, đúng phạm vi chi nhánh. Khác ở hai điểm:
 * <ul>
 *   <li>Khóa của lớp đang kết thúc được tính là ĐÃ HOÀN THÀNH — chính là lúc tư vấn khóa sau.</li>
 *   <li>Không xếp theo trend kỹ năng (cần report đã duyệt từng bé → N+1 query); xếp theo
 *       "khóa tiếp theo" do trung tâm khai, rồi level_order.</li>
 * </ul>
 * Mọi truy vấn chạy theo lô cho cả danh sách lớp, không truy vấn trong vòng lặp học viên.</p>
 */
@Service
@RequiredArgsConstructor
public class CourseRenewalServiceImpl implements CourseRenewalService {

    /** "Sắp kết thúc" = còn tối đa 2 buổi chưa diễn ra (proposal §3, bảng "Chỗ dùng"). */
    static final int MAX_REMAINING_SESSIONS = 2;
    private static final int MAX_SUGGESTIONS = 3;

    private final ClassScheduleRepository classScheduleRepository;
    private final CourseRepository courseRepository;
    private final StudentClassRepository studentClassRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<EndingClass> endingClasses(Integer rootTenantId, Integer branchId, LocalDate today) {
        @SuppressWarnings("unchecked")
        List<Object[]> classRows = entityManager.createNativeQuery("""
                SELECT c.id, c.class_name, MAX(cs.partner_id), MAX(cs.course_id),
                       COUNT(*) FILTER (WHERE cs.date >= :today), MAX(cs.date), c.closed_at IS NOT NULL
                FROM classes c
                JOIN class_schedules cs ON cs.class_id = c.id
                JOIN partners p ON p.id = cs.partner_id
                WHERE (c.closed_at IS NULL OR c.closed_at >= :closedSince)
                  AND (cs.status IS NULL OR cs.status <> 'CANCELLED')
                  AND (CAST(:branchId AS integer) IS NULL OR cs.partner_id = :branchId)
                  AND (p.id = :rootId OR p.parent_id = :rootId)
                GROUP BY c.id, c.class_name, c.closed_at
                HAVING COUNT(*) FILTER (WHERE cs.date >= :today) <= :maxRemaining
                   AND COUNT(*) FILTER (WHERE cs.date < :today) > 0
                ORDER BY COUNT(*) FILTER (WHERE cs.date >= :today), MAX(cs.date), c.id
                """)
                .setParameter("today", today).setParameter("branchId", branchId)
                .setParameter("rootId", rootTenantId).setParameter("maxRemaining", MAX_REMAINING_SESSIONS)
                .setParameter("closedSince", today.minusDays(CLOSED_LOOKBACK_DAYS).atStartOfDay())
                .getResultList();
        if (classRows.isEmpty()) return List.of();
        List<Integer> classIds = classRows.stream().map(row -> ((Number) row[0]).intValue()).toList();

        @SuppressWarnings("unchecked")
        List<Object[]> studentRows = entityManager.createNativeQuery("""
                SELECT sc.class_id, st.id, st.full_name, st.date_of_birth
                FROM student_classes sc JOIN students st ON st.id = sc.student_id
                WHERE sc.class_id IN (:classIds) AND sc.is_withdrawn = FALSE
                ORDER BY st.full_name, st.id
                """).setParameter("classIds", classIds).getResultList();
        Set<Integer> studentIds = studentRows.stream().map(row -> ((Number) row[1]).intValue())
                .collect(Collectors.toCollection(HashSet::new));

        // Khóa từng học (kể cả lớp đang kết thúc) và khóa đã xong (lớp đã đóng) của mọi học viên, 1 câu.
        Map<Integer, Set<Integer>> takenByStudent = new HashMap<>();
        Map<Integer, Set<Integer>> completedByStudent = new HashMap<>();
        if (!studentIds.isEmpty()) {
            @SuppressWarnings("unchecked")
            List<Object[]> historyRows = entityManager.createNativeQuery("""
                    SELECT DISTINCT sc.student_id, cs.course_id, (c.closed_at IS NOT NULL OR c.id IN (:classIds))
                    FROM student_classes sc
                    JOIN classes c ON c.id = sc.class_id
                    JOIN class_schedules cs ON cs.class_id = sc.class_id
                    JOIN partners p ON p.id = cs.partner_id
                    WHERE sc.student_id IN (:studentIds) AND cs.course_id IS NOT NULL
                      AND (p.id = :rootId OR p.parent_id = :rootId)
                    """).setParameter("studentIds", studentIds).setParameter("classIds", classIds)
                    .setParameter("rootId", rootTenantId).getResultList();
            for (Object[] row : historyRows) {
                Integer studentId = ((Number) row[0]).intValue();
                Integer courseId = ((Number) row[1]).intValue();
                takenByStudent.computeIfAbsent(studentId, ignored -> new HashSet<>()).add(courseId);
                if (Boolean.TRUE.equals(row[2])) completedByStudent.computeIfAbsent(studentId, ignored -> new HashSet<>()).add(courseId);
            }
        }

        List<Offering> offerings = openOfferings(rootTenantId, branchId);
        Set<Integer> courseIds = new HashSet<>();
        classRows.forEach(row -> { if (row[3] != null) courseIds.add(((Number) row[3]).intValue()); });
        takenByStudent.values().forEach(courseIds::addAll);
        Map<Integer, Course> coursesById = courseRepository.findAllById(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));

        // Câu trả lời "có học tiếp không" của khảo sát cuối khóa, theo (lớp, bé) — 1 câu cho mọi lớp.
        Map<String, String[]> surveyByClassStudent = new HashMap<>();
        @SuppressWarnings("unchecked")
        List<Object[]> surveyRows = entityManager.createNativeQuery("""
                SELECT class_id, student_id, continue_intent, status FROM course_end_surveys WHERE class_id IN (:classIds)
                """).setParameter("classIds", classIds).getResultList();
        for (Object[] survey : surveyRows) {
            surveyByClassStudent.put(((Number) survey[0]).intValue() + ":" + ((Number) survey[1]).intValue(),
                    new String[] {(String) survey[2], (String) survey[3]});
        }

        Map<Integer, List<Object[]>> studentsByClass = studentRows.stream()
                .collect(Collectors.groupingBy(row -> ((Number) row[0]).intValue(), LinkedHashMap::new, Collectors.toList()));
        List<EndingClass> result = new ArrayList<>();
        for (Object[] row : classRows) {
            Integer classId = ((Number) row[0]).intValue();
            Integer courseId = row[3] == null ? null : ((Number) row[3]).intValue();
            Course current = courseId == null ? null : coursesById.get(courseId);
            List<StudentRenewal> students = studentsByClass.getOrDefault(classId, List.of()).stream()
                    .map(student -> {
                        StudentRenewal base = renewal(student, today, offerings, coursesById,
                                takenByStudent.getOrDefault(((Number) student[1]).intValue(), Set.of()),
                                completedByStudent.getOrDefault(((Number) student[1]).intValue(), Set.of()));
                        String[] survey = surveyByClassStudent.get(classId + ":" + base.studentId());
                        return survey == null ? base : new StudentRenewal(base.studentId(), base.studentName(), base.age(),
                                base.missingBirthDate(), base.suggestions(), survey[0], survey[1]);
                    })
                    .toList();
            result.add(new EndingClass(classId, (String) row[1], row[2] == null ? null : ((Number) row[2]).intValue(),
                    courseId, current == null ? null : current.getTitle(), ((Number) row[4]).intValue(),
                    toLocalDate(row[5]), Boolean.TRUE.equals(row[6]), students));
        }
        return result;
    }

    private StudentRenewal renewal(Object[] row, LocalDate today, List<Offering> offerings, Map<Integer, Course> coursesById,
                                   Set<Integer> taken, Set<Integer> completed) {
        Integer studentId = ((Number) row[1]).intValue();
        LocalDate birthDate = toLocalDate(row[3]);
        if (birthDate == null) {
            // Thiếu ngày sinh thì không lọc tuổi được → không gợi ý thay vì gợi ý sai độ tuổi.
            return new StudentRenewal(studentId, (String) row[2], null, true, List.of(), null, null);
        }
        int age = Period.between(birthDate, today).getYears();
        Set<Integer> nextIds = new HashSet<>();
        taken.forEach(id -> {
            Course course = coursesById.get(id);
            if (course != null && course.getNextCourseIds() != null) nextIds.addAll(course.getNextCourseIds());
        });
        List<Course> accepted = new ArrayList<>();
        for (Offering offering : offerings) {
            Course course = offering.course();
            if (taken.contains(course.getId())) continue;
            if (course.getMinAge() == null || course.getMaxAge() == null
                    || age < course.getMinAge() || age > course.getMaxAge()) continue;
            if (course.getPrerequisiteCourseIds() != null && !completed.containsAll(course.getPrerequisiteCourseIds())) continue;
            accepted.add(course);
        }
        // Khóa "tiếp theo" trung tâm đã khai lên trước, rồi theo cấp độ (level_order), cuối cùng theo id cho ổn định.
        List<CourseSuggestion> suggestions = accepted.stream()
                .sorted(Comparator.comparing((Course course) -> nextIds.contains(course.getId())).reversed()
                        .thenComparing(Course::getLevelOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Course::getId))
                .limit(MAX_SUGGESTIONS)
                .map(course -> {
                    boolean next = nextIds.contains(course.getId());
                    List<String> reasons = new ArrayList<>();
                    if (next) reasons.add("NEXT_COURSE");
                    reasons.add("AGE_MATCH");
                    reasons.add("OPEN_CLASS");
                    return new CourseSuggestion(course.getId(), course.getTitle(), course.getLevel(), next, List.copyOf(reasons));
                })
                .toList();
        return new StudentRenewal(studentId, (String) row[2], age, false, suggestions, null, null);
    }

    /** Lớp đang mở còn chỗ trong phạm vi, mỗi khóa giữ một offering. Sĩ số tính bằng 1 câu GROUP BY. */
    private List<Offering> openOfferings(Integer rootTenantId, Integer branchId) {
        List<ClassSchedule> schedules = branchId == null
                ? classScheduleRepository.findOpenGrowthCourseOfferingsInRoot(rootTenantId)
                : classScheduleRepository.findOpenGrowthCourseOfferingsInBranch(branchId);
        List<Integer> classIds = schedules.stream().map(ClassSchedule::getClassEntity).filter(Objects::nonNull)
                .map(ClassEntity::getId).distinct().toList();
        Map<Integer, Integer> activeByClass = new HashMap<>();
        if (!classIds.isEmpty()) {
            for (Object[] row : studentClassRepository.countActiveGroupedByClassIdIn(classIds)) {
                activeByClass.put((Integer) row[0], ((Number) row[1]).intValue());
            }
        }
        Map<Integer, Offering> byCourse = new LinkedHashMap<>();
        for (ClassSchedule schedule : schedules) {
            Course course = schedule.getCourse();
            ClassEntity clazz = schedule.getClassEntity();
            if (course == null || course.getId() == null || clazz == null || !clazz.isAcceptingEnrollments()) continue;
            if (!clazz.hasCapacity(activeByClass.getOrDefault(clazz.getId(), 0))) continue;
            byCourse.putIfAbsent(course.getId(), new Offering(course));
        }
        return List.copyOf(byCourse.values());
    }

    private static LocalDate toLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDate date) return date;
        if (value instanceof java.sql.Date date) return date.toLocalDate();
        if (value instanceof java.sql.Timestamp ts) return ts.toLocalDateTime().toLocalDate();
        if (value instanceof java.time.LocalDateTime dateTime) return dateTime.toLocalDate();
        return LocalDate.parse(value.toString().substring(0, 10));
    }

    private record Offering(Course course) {}
}
