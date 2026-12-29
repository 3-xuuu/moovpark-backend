package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.ClassService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.services.AcademicCalendarService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * ClassService — CRUD cho lớp học.
 * Story-telling: mỗi method public đọc như 1 câu chuyện ngắn gọn,
 * chi tiết mapping nằm trong private helpers.
 */
@Service
@RequiredArgsConstructor
public class ClassServiceImpl implements ClassService {

    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final PlanQuotaValidator quotaValidator;
    private final CourseRepository courseRepository;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final AcademicCalendarService academicCalendarService;
    private final com.moovpark.moovparkbackend.services.SeatWaitlistService seatWaitlistService;
    private final com.moovpark.moovparkbackend.services.ScheduleService scheduleService;

    /**
     * WHY batch resolve studentCount truoc khi map?
     *   → toSummary() cu goi countActiveByClassId() per row → N+1 (50 class = 50 query).
     *   → Gio: 1 query findByPartnerIdWithTeacher + 1 batch GROUP BY count = 2 query total.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ClassResponse.ClassSummary> listClasses(Integer partnerId) {
        var classes = classRepository.findByPartnerIdWithTeacher(partnerId);
        if (classes.isEmpty()) return List.of();

        List<Integer> classIds = classes.stream().map(ClassEntity::getId).toList();
        Map<Integer, Long> countMap = studentClassRepository.countActiveGroupedByClassIdIn(classIds).stream()
                .collect(Collectors.toMap(
                        row -> (Integer) row[0],
                        row -> (Long) row[1]));

        Map<Integer, String> courseTitles = courseTitlesOf(classes);
        return classes.stream()
                .map(c -> toSummaryWithCount(c, countMap.getOrDefault(c.getId(), 0L).intValue(), courseTitles))
                .toList();
    }

    /**
     * Paginated class list — 2-query pattern + batch student count.
     * WHY: Same problem as students — Pageable + JOIN FETCH gây multiplication.
     *      Tach 2 query: page IDs (no fetch) → fetch detail + batch count.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<ClassResponse.ClassSummary> pageClasses(Integer partnerId, String search, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();
        Page<Integer> idPage = classRepository.pageClassIds(partnerId, normalizedSearch, pageable);
        if (idPage.isEmpty()) return new PageImpl<>(List.of(), pageable, idPage.getTotalElements());

        List<Integer> orderedIds = idPage.getContent();
        List<ClassEntity> classes = classRepository.findByIdInWithTeacher(orderedIds);

        // Batch count students cho cac class trong page (re-use query đã có từ đợt 1).
        Map<Integer, Long> countMap = studentClassRepository.countActiveGroupedByClassIdIn(orderedIds).stream()
                .collect(Collectors.toMap(
                        row -> (Integer) row[0],
                        row -> (Long) row[1]));

        Map<Integer, ClassEntity> byId = classes.stream()
                .collect(Collectors.toMap(ClassEntity::getId, c -> c, (a, b) -> a));

        Map<Integer, String> courseTitles = courseTitlesOf(classes);
        List<ClassResponse.ClassSummary> summaries = orderedIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(c -> toSummaryWithCount(c, countMap.getOrDefault(c.getId(), 0L).intValue(), courseTitles))
                .toList();

        return new PageImpl<>(summaries, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public ClassResponse.ClassDetail getClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        // JOIN FETCH variant → tranh N+1 khi map sc.getStudent().getFullName() trong loop.
        var students = studentClassRepository.findByClassIdWithStudent(classId)
                .stream()
                .map(sc -> new ClassResponse.StudentInClass(
                        sc.getStudentId(),
                        sc.getStudent() != null ? sc.getStudent().getFullName() : null,
                        sc.isWithdrawn(),
                        sc.getRegistrationDate(),
                        sc.getCompletionResult() == null ? null : sc.getCompletionResult().name()
                ))
                .toList();

        return new ClassResponse.ClassDetail(
                clazz.getId(),
                clazz.getClassName(),
                clazz.getNote(),
                clazz.getCapacity(),
                clazz.getNumberOfSessions(),
                clazz.getTeacherId(),
                clazz.getTeacher() != null ? clazz.getTeacher().getFullName() : null,
                clazz.getPartnerId(),
                students,
                clazz.getClosedAt(),
                clazz.getCreatedAt(),
                clazz.getCourseId(),
                clazz.getCourseId() == null ? null : courseTitlesOf(List.of(clazz)).get(clazz.getCourseId()),
                clazz.getStartDate(),
                clazz.getEndDate(),
                clazz.getClassMode(),
                clazz.isAllowTrial(),
                clazz.getCancellationStartedAt(),
                clazz.getRoom()
        );
    }

    @Override
    @Transactional
    public ClassResponse.ClassSummary createClass(ClassCreateRequest request, Integer partnerId) {
        // TC-B-02: a new cohort/rolling class must declare its course and capacity.
        // Update keeps the old contract so legacy classes can still be edited.
        if (request.courseId() == null) {
            throw new BusinessException("COURSE_REQUIRED", "Choose the course this class teaches.");
        }
        if (request.capacity() == null) {
            throw new BusinessException("CAPACITY_REQUIRED", "Class capacity is required and must be greater than 0.");
        }
        // Quota gate (plan_limits): chan khi cham tran so lop cua goi.
        quotaValidator.assertCanAdd(QuotaResource.CLASS, partnerId);
        guardDuplicateClassName(request.className(), partnerId);
        assertCourseAndDates(request, partnerId);
        assertTeacherInTenant(request.teacherId(), partnerId);

        var clazz = ClassEntity.builder()
                .partnerId(partnerId)
                .className(request.className())
                .note(request.note())
                .capacity(request.capacity())
                .numberOfSessions(request.numberOfSessions())
                .teacherId(request.teacherId())
                .courseId(request.courseId())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .classMode(request.classMode() != null ? request.classMode() : ClassMode.COHORT)
                .room(blankToNull(request.room()))
                .build();

        if (Boolean.TRUE.equals(request.generateSessions())) assertSessionInput(request);

        var saved = classRepository.save(clazz);
        // Lớp theo khoá có khoá + ngày → tự có kỳ riêng để làm học bạ (HOC_BA plan Q2).
        academicCalendarService.syncClassPeriod(saved);
        if (Boolean.TRUE.equals(request.generateSessions())) generateSessions(saved, request);
        return toSummary(saved);
    }

    /** TC-B-02: the schedule must be complete before a class is saved with generateSessions. */
    private static void assertSessionInput(ClassCreateRequest request) {
        if (request.weeklySlots() == null || request.weeklySlots().isEmpty() || request.startDate() == null
                || request.endDate() == null && (request.numberOfSessions() == null || request.numberOfSessions() <= 0)) {
            throw new BusinessException("SCHEDULE_INPUT_REQUIRED",
                    "To generate sessions provide weeklySlots, startDate and an endDate or numberOfSessions.");
        }
    }

    /** TC-B-02: sessions follow the weekly slots, skip center holidays and stop at endDate (or numberOfSessions). */
    private void generateSessions(ClassEntity saved, ClassCreateRequest request) {
        boolean byCount = request.endDate() == null;
        var items = request.weeklySlots().stream()
                .map(slot -> new com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest.WeeklyItem(
                        saved.getId(), saved.getCourseId(), saved.getTeacherId(),
                        slot.dayOfWeek(), slot.startTime(), slot.endTime(), null))
                .toList();
        try {
            scheduleService.createWeeklySchedule(new com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest(
                    saved.getPartnerId(), request.startDate(), byCount ? request.startDate() : request.endDate(), items, byCount));
        } catch (IllegalStateException conflict) {
            // Roll the class back too: a class saved without its sessions is the defect this option removes.
            throw new BusinessException("SCHEDULE_GENERATION_FAILED", conflict.getMessage());
        }
    }

    @Override
    @Transactional
    public ClassResponse.ClassSummary updateClass(Integer classId, ClassCreateRequest request, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);

        // WHY: Chỉ check duplicate nếu tên thực sự thay đổi
        if (!clazz.getClassName().equals(request.className())) {
            guardDuplicateClassName(request.className(), partnerId);
        }

        clazz.setClassName(request.className());
        clazz.setNote(request.note());
        clazz.setCapacity(request.capacity());
        clazz.setNumberOfSessions(request.numberOfSessions());
        assertTeacherInTenant(request.teacherId(), partnerId);
        clazz.setTeacherId(request.teacherId());
        assertCourseAndDates(request, partnerId);
        // Khoá / ngày ghi đúng giá trị client gửi (null = bỏ liên kết). classMode null = giữ nguyên: form cũ không
        // gửi trường này không được âm thầm đổi lớp liên tục về lớp theo khoá.
        clazz.setCourseId(request.courseId());
        clazz.setStartDate(request.startDate());
        clazz.setEndDate(request.endDate());
        if (request.classMode() != null) clazz.setClassMode(request.classMode());
        if (request.room() != null) clazz.setRoom(blankToNull(request.room()));

        var saved = classRepository.save(clazz);
        academicCalendarService.syncClassPeriod(saved);
        // Tăng sĩ số nhả thêm chỗ → mời người đầu hàng chờ.
        seatWaitlistService.offerFreeSeats(saved.getId());
        return toSummary(saved);
    }

    @Override
    @Transactional
    public void deleteClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        if (clazz.getCancellationStartedAt() != null) throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CLASS_CANCELLATION_STARTED", "Cancellation history cannot be deleted.");
        try {
            classRepository.delete(clazz);
            classRepository.flush(); // surface the foreign key here, not at commit as a 500
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new com.moovpark.moovparkbackend.exceptions.ConflictException("CLASS_IN_USE",
                    "This class already has sessions, registrations or charges. Close the class instead of deleting it.");
        }
    }

    @Override
    @Transactional
    public void closeClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        if (clazz.isCancellationPending()) throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CLASS_CANCELLATION_PENDING", "Resume cancellation to settle all enrollments before closing this class.");
        clazz.close();
        classRepository.save(clazz);
    }

    @Override
    @Transactional
    public void reopenClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        clazz.reopen();
        classRepository.save(clazz);
    }

    // ──────────────────── Private helpers ────────────────────

    private ClassEntity findOwnedClass(Integer classId, Integer partnerId) {
        return classRepository.findByIdAndPartnerId(classId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
    }

    private void guardDuplicateClassName(String className, Integer partnerId) {
        if (classRepository.existsByClassNameAndPartnerId(className, partnerId)) {
            throw new BusinessException("A class with name '%s' already exists.".formatted(className));
        }
    }

    /**
     * Per-row toSummary cho tao/update — single class, OK 1 query count.
     * WHY giu method nay: createClass/updateClass tra ve summary cua 1 entity moi save,
     *   khong nam trong list → batch overhead khong giup gi.
     */
    private ClassResponse.ClassSummary toSummary(ClassEntity c) {
        return toSummaryWithCount(c, studentClassRepository.countActiveByClassId(c.getId()), courseTitlesOf(List.of(c)));
    }

    /**
     * Khoá phải tồn tại và CÙNG cây tenant với lớp (lớp của chi nhánh A dạy khoá của chi nhánh B trong cùng chuỗi là
     * hợp lệ; khoá của trung tâm khác thì không — nếu không, đoán được id khoá là đủ để gắn lớp vào khoá của người
     * khác). Ngày bế giảng không được trước ngày khai giảng.
     */
    /**
     * Giáo viên gán cho lớp phải thuộc cùng tenant gốc với lớp (invariant: 1 teacher = 1 rootTenantId).
     * Cùng thông điệp với "không tồn tại" để không lộ giáo viên của tenant khác có thật hay không.
     */
    private void assertTeacherInTenant(Integer teacherId, Integer partnerId) {
        if (teacherId == null) return;
        var teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
        Integer classRoot = rootOf(partnerId);
        if (classRoot == null || !classRoot.equals(teacher.getRootTenantId())) {
            throw new ResourceNotFoundException("Teacher not found.");
        }
    }

    private void assertCourseAndDates(ClassCreateRequest request, Integer partnerId) {
        if (request.startDate() != null && request.endDate() != null
                && request.endDate().isBefore(request.startDate())) {
            throw new BusinessException("The end date cannot be before the start date.");
        }
        if (request.courseId() == null) return;
        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course not found."));
        Integer classRoot = rootOf(partnerId);
        Integer courseRoot = rootOf(course.getPartnerId());
        if (classRoot == null || !classRoot.equals(courseRoot)) {
            // Cùng thông điệp với "không tồn tại": không lộ khoá của tenant khác có thật hay không.
            throw new ResourceNotFoundException("Course not found.");
        }
    }

    private Integer rootOf(Integer nodeId) {
        return partnerRepository.findById(nodeId)
                .map(p -> p.resolveTenantRootId() != null ? p.resolveTenantRootId() : p.getId())
                .orElse(null);
    }

    /** Tiêu đề khoá cho cả lô lớp bằng 1 query (tránh N+1 ở danh sách). Lớp chưa gắn khoá không có mặt trong map. */
    private Map<Integer, String> courseTitlesOf(List<ClassEntity> classes) {
        List<Integer> courseIds = classes.stream().map(ClassEntity::getCourseId)
                .filter(Objects::nonNull).distinct().toList();
        if (courseIds.isEmpty()) return Map.of();
        return courseRepository.findAllById(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, c -> c.getTitle() == null ? "" : c.getTitle(), (a, b) -> a));
    }

    private ClassResponse.ClassSummary toSummaryWithCount(ClassEntity c, int studentCount,
                                                          Map<Integer, String> courseTitles) {
        return new ClassResponse.ClassSummary(
                c.getId(),
                c.getClassName(),
                c.getNote(),
                c.getCapacity(),
                c.getNumberOfSessions(),
                studentCount,
                // teacherId đọc trực tiếp từ cột FK (không lazy-load entity Teacher).
                c.getTeacherId(),
                c.getTeacher() != null ? c.getTeacher().getFullName() : null,
                // partner được JOIN FETCH ở query list/page (findByPartnerIdWithTeacher /
                // findByIdInWithTeacher) → getName() không gây N+1. Create/update single-row
                // dùng lazy load 1 query, chấp nhận được.
                c.getPartnerId(),
                c.getPartner() != null ? c.getPartner().getName() : null,
                c.getClosedAt(),
                c.getCreatedAt(),
                c.getCourseId(),
                c.getCourseId() == null ? null : courseTitles.get(c.getCourseId()),
                c.getStartDate(),
                c.getEndDate(),
                c.getClassMode(),
                c.isAllowTrial(),
                c.getCancellationStartedAt(),
                c.getRoom()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
