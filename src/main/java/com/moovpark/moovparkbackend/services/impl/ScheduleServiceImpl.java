package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests;
import com.moovpark.moovparkbackend.dto.response.KidsmoovResponses;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.ClassScheduleLesson;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.services.ScheduleChangeService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import com.moovpark.moovparkbackend.utils.ResolveDateRange;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduleServiceImpl implements ScheduleService {

    private final ClassScheduleRepository scheduleRepository;
    private final com.moovpark.moovparkbackend.services.GuardianAccessService guardianAccess;
    private final ClassScheduleLessonRepository scheduleLessonRepository;
    private final ClassRepository classRepository;
    private final LessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;
    private final StudentClassRepository studentClassRepository;
    private final PartnerRepository partnerRepository;
    private final TeacherRepository teacherRepository;
    private final com.moovpark.moovparkbackend.services.MakeupService makeupService;
    private final com.moovpark.moovparkbackend.services.HolidayCalendarService holidayCalendar;
    private final com.moovpark.moovparkbackend.services.ScheduleChangeService scheduleChanges;
    private final com.moovpark.moovparkbackend.services.TenantClock clock;

    /**
     * Resolve GV cho 1 buổi học của lớp {@code classId}.
     *
     * <p><b>WHY centralize:</b> Quy tắc "GV buổi học = GV chủ nhiệm của lớp" là
     * invariant nghiệp vụ dùng chung cho cả single & weekly flow → gom 1 chỗ (DRY)
     * và đảm bảo BE là tầng phán quyết, không tin teacherId tuỳ tiện từ client.</p>
     *
     * @param override teacherId do client chỉ định để DẠY THAY (buổi đơn/phụ đạo).
     *                 {@code null} → dùng GV chủ nhiệm của lớp.
     * @throws IllegalStateException nếu lớp không tồn tại, hoặc chưa gán chủ nhiệm
     *         mà client cũng không truyền override (không thể tạo buổi không có GV).
     */
    private Integer resolveTeacherForClass(Integer classId, Integer override) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new IllegalStateException(
                        "Class not found: %d".formatted(classId)));

        Integer teacherId;
        if (override != null) {
            teacherId = override; // dạy thay — tôn trọng chỉ định của admin
        } else {
            if (clazz.getTeacherId() == null) {
                throw new IllegalStateException(
                        "Class '%s' has no homeroom teacher assigned. Please assign a teacher to the class first."
                                .formatted(clazz.getClassName()));
            }
            teacherId = clazz.getTeacherId();
        }

        // ROLE-AUDIT P1-11 (22/09/2026): GV inactive không được đứng buổi học nào —
        // cả chủ nhiệm mặc định lẫn dạy thay (override). Kiểm ở ĐÂY (1 chỗ, DRY) vì
        // cả createSchedule (đơn) lẫn vòng lặp weekly đều đi qua hàm này.
        teacherRepository.findById(teacherId).ifPresent(teacher -> {
            if (!teacher.isActive()) {
                throw new IllegalStateException(
                        "Teacher '%s' is inactive and cannot be assigned to any schedule."
                                .formatted(teacher.getFullName()));
            }
        });

        return teacherId;
    }

    /**
     * Cùng điều kiện so giờ với {@code existsConflictCount}: {@code start < end_time AND end > start_time}
     * (so chặt — chạm mép không tính trùng); giờ NULL ở DB không bao giờ trùng (so sánh với NULL là false).
     */
    static boolean overlapsExisting(List<ClassSchedule> existing, LocalDate date,
                                    LocalTime startTime, LocalTime endTime) {
        if (startTime == null || endTime == null) return false;
        for (ClassSchedule s : existing) {
            if (!date.equals(s.getDate()) || s.getStartTime() == null || s.getEndTime() == null) continue;
            if (startTime.isBefore(s.getEndTime()) && endTime.isAfter(s.getStartTime())) return true;
        }
        return false;
    }

    /** Phòng mặc định của lớp, null nếu lớp chưa chỉ định phòng. */
    private String roomOfClass(Integer classId) {
        return classId == null ? null : classRepository.findById(classId).map(ClassEntity::getRoom).orElse(null);
    }

    @Override
    public boolean hasConflict(Integer teacherId, Integer classId,
                                LocalDate date, LocalTime startTime, LocalTime endTime) {
        return scheduleRepository.existsConflict(
                teacherId, classId, date, startTime, endTime, ScheduleStatus.SCHEDULED)
                // TC-B-03: học viên đang học ở cả hai lớp không thể ngồi hai buổi trùng giờ.
                || scheduleRepository.existsStudentConflict(classId, date, startTime, endTime, null)
                // TC-B-03: hai lớp dùng chung một phòng không có buổi trùng giờ.
                || scheduleRepository.existsRoomConflict(classId, roomOfClass(classId), date, startTime, endTime, null);
    }

    /** TC-B-02: an inverted session slips through every overlap check, so it is refused up front. */
    private static void assertEndsAfterStart(LocalTime startTime, LocalTime endTime) {
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                    "INVALID_TIME_RANGE", "The end time must be after the start time.");
        }
    }

    @Override
    @Transactional
    public ClassSchedule createSchedule(Integer teacherId, Integer classId, Integer courseId,
                                        Integer partnerId, LocalDate date,
                                        LocalTime startTime, LocalTime endTime,
                                        List<Integer> lessonIds) {

        assertEndsAfterStart(startTime, endTime);
        // GV mặc định = chủ nhiệm lớp. teacherId truyền vào chỉ là OVERRIDE (dạy thay
        // cho buổi học bù/phụ đạo). null → dùng chủ nhiệm. Xem resolveTeacherForClass.
        teacherId = resolveTeacherForClass(classId, teacherId);

        if (hasConflict(teacherId, classId, date, startTime, endTime)) {
            throw new IllegalStateException("Schedule conflict detected!");
        }

        ClassSchedule schedule = ClassSchedule.builder()
                .teacherId(teacherId)
                .classId(classId)
                .courseId(courseId)
                .partnerId(partnerId)
                .date(date)
                .startTime(startTime)
                .endTime(endTime)
                .room(roomOfClass(classId))
                .status(ScheduleStatus.SCHEDULED)
                .build();

        ClassSchedule saved = scheduleRepository.save(schedule);
        // TC-B-04: a single session on a center holiday is allowed (makeup days) but the caller gets the holiday name to warn.
        if (partnerId != null) {
            Integer rootId = partnerRepository.findById(partnerId).map(Partner::resolveTenantRootId).orElse(null);
            if (rootId != null) {
                holidayCalendar.list(rootId, date.getYear()).stream()
                        .filter(h -> date.equals(h.getHolidayDate())).findFirst()
                        .ifPresent(h -> saved.setHolidayName(h.getName()));
            }
        }

        // Gắn giáo án (lesson) cho buổi học để phụ huynh + giáo viên biết nội dung sẽ dạy.
        List<ClassScheduleLesson> links = buildLessonLinks(saved.getId(), courseId, lessonIds);
        if (!links.isEmpty()) {
            scheduleLessonRepository.saveAll(links);
        }

        return saved;
    }

    /**
     * Build danh sách junction {@link ClassScheduleLesson} cho 1 buổi học.
     *
     * <p><b>WHY validate {@code courseId} khớp:</b> Mỗi lesson thuộc đúng 1 course
     * ({@code lesson.courseId}). Buổi học cũng gắn 1 course. Nếu FE gửi lesson của
     * course khác (do cache cũ / bug) ta phải loại bỏ để giữ data integrity — buổi
     * học không thể dạy giáo án không thuộc course của nó.</p>
     *
     * <p><b>WHY graceful filter thay vì throw:</b> {@code lessonIds} là optional,
     * không phải input nghiệp vụ bắt buộc. Một lesson lạ không nên làm hỏng cả thao
     * tác tạo lịch (vốn là dữ liệu quan trọng hơn). Lesson không hợp lệ bị bỏ qua +
     * log WARN để truy vết, thay vì rollback toàn bộ.</p>
     *
     * <p><b>WHY {@link LinkedHashSet}:</b> dedup lessonId trùng (FE có thể gửi lặp)
     * đồng thời giữ thứ tự chọn — composite PK (scheduleId, lessonId) sẽ vỡ nếu insert trùng.</p>
     */
    private List<ClassScheduleLesson> buildLessonLinks(Integer scheduleId, Integer courseId, List<Integer> lessonIds) {
        if (lessonIds == null || lessonIds.isEmpty()) {
            return List.of();
        }

        Set<Integer> distinctIds = new LinkedHashSet<>(lessonIds);
        Map<Integer, Lesson> lessonsById = lessonRepository.findAllById(distinctIds).stream()
                .collect(Collectors.toMap(Lesson::getId, l -> l));

        List<ClassScheduleLesson> links = new ArrayList<>(distinctIds.size());
        for (Integer lessonId : distinctIds) {
            Lesson lesson = lessonsById.get(lessonId);
            if (lesson == null) {
                log.warn("[Schedule] Bỏ qua lessonId={} (không tồn tại) khi gắn vào schedule {}", lessonId, scheduleId);
                continue;
            }
            if (courseId != null && lesson.getCourseId() != courseId) {
                log.warn("[Schedule] Bỏ qua lessonId={} (thuộc course {}) không khớp course {} của schedule {}",
                        lessonId, lesson.getCourseId(), courseId, scheduleId);
                continue;
            }
            links.add(ClassScheduleLesson.builder()
                    .classScheduleId(scheduleId)
                    .lessonId(lessonId)
                    // Set lesson in-memory để mapToDto render được title/content ngay trong
                    // response create (không cần FE reload). Field `lesson` là insertable=false
                    // → KHÔNG ảnh hưởng câu INSERT (Hibernate dùng cột lesson_id).
                    .lesson(lesson)
                    .build());
        }
        return links;
    }

    @Override
    @Transactional
    public ClassSchedule updateSchedule(Integer scheduleId, KidsmoovRequests.UpdateScheduleRequest request) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Schedule not found"));

        Integer newTeacherId = request.teacherId() != null ? request.teacherId() : schedule.getTeacherId();
        LocalTime newStartTime = request.startTime() != null ? request.startTime() : schedule.getStartTime();
        LocalTime newEndTime = request.endTime() != null ? request.endTime() : schedule.getEndTime();
        LocalDate newDate = request.date() != null ? request.date() : schedule.getDate();
        // Only when a time is being changed: older inverted sessions can still be cancelled.
        if (request.startTime() != null || request.endTime() != null) assertEndsAfterStart(newStartTime, newEndTime);
        // A6-02: dời buổi sang ngày khác (cùng lớp). Không dời về quá khứ, không dời buổi đã huỷ.
        if (request.date() != null && !request.date().equals(schedule.getDate())) {
            if (schedule.getStatus() == ScheduleStatus.CANCELLED) {
                throw new IllegalStateException("A cancelled session cannot be moved.");
            }
            if (request.date().isBefore(clock.today(schedule.getPartnerId()))) {
                throw new IllegalStateException("A session cannot be moved into the past.");
            }
        }

        // Check conflicts excluding self
        if (scheduleRepository.existsConflictExclude(
                schedule.getId(), newTeacherId, schedule.getClassId(), newDate, newStartTime, newEndTime, ScheduleStatus.SCHEDULED)
                || scheduleRepository.existsStudentConflict(schedule.getClassId(), newDate, newStartTime, newEndTime,
                        schedule.getId())
                || scheduleRepository.existsRoomConflict(schedule.getClassId(), schedule.getRoom(), newDate, newStartTime, newEndTime,
                        schedule.getId())) {
            throw new IllegalStateException("Schedule conflict detected for the updated time/teacher!");
        }

        ScheduleChangeService.Before before = ScheduleChangeService.Before.of(schedule);
        schedule.setTeacherId(newTeacherId);
        schedule.setStartTime(newStartTime);
        schedule.setEndTime(newEndTime);
        schedule.setDate(newDate);
        ScheduleStatus previousStatus = schedule.getStatus();
        if (request.status() != null) {
            schedule.setStatus(ScheduleStatus.valueOf(request.status()));
        }

        ClassSchedule saved = scheduleRepository.save(schedule);
        // Trung tâm huỷ buổi → thêm buổi bù cả lớp (mặc định) hoặc cấp quyền học bù cá nhân, và báo phụ huynh + giáo viên.
        if (saved.getStatus() == ScheduleStatus.CANCELLED && previousStatus != ScheduleStatus.CANCELLED) {
            scheduleChanges.onCancelled(saved);
        } else if (saved.getStatus() != ScheduleStatus.CANCELLED) {
            scheduleChanges.onChanged(saved, before);
        }

        // Replace lessons khi client gửi lessonIds (null = giữ nguyên — xem doc DTO).
        if (request.lessonIds() != null) {
            // Xoá hết junction cũ rồi insert lại theo danh sách mới (idempotent).
            scheduleLessonRepository.deleteByScheduleId(saved.getId());
            List<ClassScheduleLesson> links = buildLessonLinks(
                    saved.getId(), saved.getCourseId(), request.lessonIds());
            if (!links.isEmpty()) {
                scheduleLessonRepository.saveAll(links);
            }
            // Đồng bộ in-memory để mọi đọc sau trong cùng request thấy đúng state.
            saved.setScheduleLessons(links);
        }

        return saved;
    }

    @Override
    @Transactional
    public void deleteSchedule(Integer scheduleId) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Schedule not found"));
        try {
            scheduleRepository.delete(schedule);
            // WHY flush ngay: FK (điểm danh, check-in, bài tập, đơn nghỉ) chỉ nổ khi flush; để tới commit
            // thì lỗi thoát khỏi method và thành 500 thay vì 409 có thông điệp.
            scheduleRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new com.moovpark.moovparkbackend.exceptions.ConflictException("SCHEDULE_IN_USE",
                    "Schedule already has attendance, check-ins, assignments or leave requests. Cancel it instead of deleting.");
        }
    }

    @Override
    @Transactional
    public void deleteSchedulesByWeek(LocalDate fromDate, LocalDate toDate, Integer classId) {
        List<ClassSchedule> schedules = scheduleRepository.findByClassId(classId).stream()
                .filter(s -> !s.getDate().isBefore(fromDate) && !s.getDate().isAfter(toDate))
                .collect(Collectors.toList());

        try {
            scheduleRepository.deleteAll(schedules);
            scheduleRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new com.moovpark.moovparkbackend.exceptions.ConflictException("SCHEDULE_IN_USE",
                    "Some schedules already have attendance, check-ins, assignments or leave requests. Cancel them instead of deleting.");
        }
    }

    @Override
    @Transactional
    public List<KidsmoovResponses.ScheduleDto> createWeeklySchedule(KidsmoovRequests.CreateWeeklyScheduleRequest request) {
        request.items().forEach(item -> assertEndsAfterStart(item.startTime(), item.endTime()));
        LocalDate from = request.fromDate();
        LocalDate to = request.toDate();
        List<ClassSchedule> batch = new ArrayList<>();
        // Parallel lists aligned theo index với `batch`: giáo án + course của từng buổi.
        // WHY tách parallel list thay vì set thẳng vào entity: ClassScheduleLesson cần
        //   scheduleId (PK) — chỉ có sau khi saveAll. Nên ta hoãn build junction tới sau khi save.
        List<List<Integer>> lessonIdsPerSchedule = new ArrayList<>();
        List<Integer> courseIdPerSchedule = new ArrayList<>();

        // A6-01/A6-05: bỏ ngày nghỉ của trung tâm; với untilSessionsComplete thì kéo dài qua toDate tới khi lớp đủ
        // numberOfSessions (tính cả buổi đã có, trừ buổi huỷ) thay vì cắt theo khoảng ngày.
        Integer rootId = partnerRepository.findById(request.partnerId())
                .map(Partner::resolveTenantRootId).orElse(request.partnerId());
        boolean untilComplete = Boolean.TRUE.equals(request.untilSessionsComplete());
        LocalDate hardTo = untilComplete ? from.plusYears(2) : to;
        Set<LocalDate> holidays = holidayCalendar.datesBetween(rootId, from, hardTo);
        Map<Integer, Integer> needed = new java.util.HashMap<>();
        if (untilComplete) {
            for (Integer classId : request.items().stream().map(KidsmoovRequests.CreateWeeklyScheduleRequest.WeeklyItem::classId)
                    .collect(Collectors.toCollection(LinkedHashSet::new))) {
                Integer total = classRepository.findById(classId).map(ClassEntity::getNumberOfSessions).orElse(null);
                if (total != null && total > 0) {
                    needed.put(classId, (int) (total - scheduleRepository.countActiveByClassId(classId)));
                }
            }
        }

        record Slot(KidsmoovRequests.CreateWeeklyScheduleRequest.WeeklyItem item, Integer teacherId,
                    List<ClassSchedule> existing) {}
        List<Slot> slots = new ArrayList<>();
        for (var item : request.items()) {
            // GV của mọi buổi sinh ra từ item này: ưu tiên teacherId admin chỉ định
            // riêng cho slot (1 lớp nhiều GV dạy); null → fallback chủ nhiệm của lớp.
            // Resolve 1 lần / item (không trong vòng lặp ngày) để tránh N query thừa.
            final Integer itemTeacherId = resolveTeacherForClass(item.classId(), item.teacherId());
            // Buổi đã có của GV/lớp trong cả khoảng: 1 câu cho khung này (trước: 1 câu mỗi buổi sinh ra).
            slots.add(new Slot(item, itemTeacherId, scheduleRepository.findConflictCandidates(
                    itemTeacherId, item.classId(), from, hardTo, ScheduleStatus.SCHEDULED)));
        }

        // Duyệt theo ngày (không theo khung) để "đủ số buổi" cắt đúng buổi cuối cùng theo thời gian.
        for (LocalDate date = from; !date.isAfter(hardTo); date = date.plusDays(1)) {
            if (holidays.contains(date)) continue;
            LocalDate currentDate = date;
            for (Slot slot : slots) {
                var item = slot.item();
                if (date.getDayOfWeek() != item.dayOfWeek()) continue;
                Integer need = needed.get(item.classId());
                if (untilComplete && need != null) {
                    if (need <= 0) continue;
                } else if (date.isAfter(to)) {
                    continue;
                }
                final Integer itemTeacherId = slot.teacherId();

                if (overlapsExisting(slot.existing(), currentDate, item.startTime(), item.endTime())) {
                    throw new IllegalStateException("Schedule conflict detected on %s at %s - %s. It seems the teacher or class is already busy at this time."
                            .formatted(currentDate, item.startTime(), item.endTime()));
                }

                // Internal batch conflict check
                boolean internalConflict = batch.stream().anyMatch(s ->
                        s.getDate().equals(currentDate)
                        && (s.getTeacherId().equals(itemTeacherId) || s.getClassId().equals(item.classId()))
                        && item.startTime().isBefore(s.getEndTime())
                        && item.endTime().isAfter(s.getStartTime())
                );

                if (internalConflict) {
                    throw new IllegalStateException("Batch duplicate conflict on %s at %s. You've added overlapping slots in the same form."
                            .formatted(currentDate, item.startTime()));
                }

                // TC-B-03: tạo lịch tuần cũng phải tránh học viên học hai lớp trùng giờ và trùng phòng.
                String slotRoom = roomOfClass(item.classId());
                if (scheduleRepository.existsStudentConflict(item.classId(), currentDate, item.startTime(), item.endTime(), null)
                        || scheduleRepository.existsRoomConflict(item.classId(), slotRoom, currentDate, item.startTime(), item.endTime(), null)) {
                    throw new IllegalStateException("Schedule conflict detected on %s at %s - %s. A student or the room is already booked at this time."
                            .formatted(currentDate, item.startTime(), item.endTime()));
                }
                ClassSchedule schedule = ClassSchedule.builder()
                        .teacherId(itemTeacherId)
                        .classId(item.classId())
                        .courseId(item.courseId())
                        .partnerId(request.partnerId())
                        .date(currentDate)
                        .startTime(item.startTime())
                        .endTime(item.endTime())
                        .room(slotRoom)
                        .status(ScheduleStatus.SCHEDULED)
                        .build();

                batch.add(schedule);
                lessonIdsPerSchedule.add(item.lessonIds());
                courseIdPerSchedule.add(item.courseId());
                if (need != null) needed.put(item.classId(), need - 1);
            }
            if (untilComplete && request.items().stream()
                    .allMatch(i -> needed.containsKey(i.classId()) && needed.get(i.classId()) <= 0)) {
                break;
            }
        }

        List<ClassSchedule> saved = scheduleRepository.saveAll(batch);

        // Gắn giáo án cho từng buổi. saveAll giữ nguyên thứ tự input → index khớp 1-1
        // với các parallel list ở trên. Gom toàn bộ junction vào 1 saveAll để tránh N queries.
        List<ClassScheduleLesson> allLinks = new ArrayList<>();
        for (int i = 0; i < saved.size(); i++) {
            List<ClassScheduleLesson> links = buildLessonLinks(
                    saved.get(i).getId(), courseIdPerSchedule.get(i), lessonIdsPerSchedule.get(i));
            if (!links.isEmpty()) {
                // Populate in-memory để mapBatch trả luôn lesson trong response.
                // WHY an toàn: scheduleLessons là inverse-side (mappedBy) + không cascade
                //   → gán list trực tiếp không tạo side-effect khi flush; junction được
                //   persist riêng qua scheduleLessonRepository bên dưới.
                saved.get(i).setScheduleLessons(links);
                allLinks.addAll(links);
            }
        }
        if (!allLinks.isEmpty()) {
            scheduleLessonRepository.saveAll(allLinks);
        }

        return mapBatch(saved, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Lesson> getLessonsByCourse(Integer courseId) {
        return lessonRepository.findByCourseId(courseId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByPartner(Integer partnerId, LocalDate from, LocalDate to) {
        List<ClassSchedule> schedules = scheduleRepository.findByPartnerIdAndDateBetween(partnerId, from, to);
        return mapBatch(schedules, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByComplex(Integer complexId, LocalDate from, LocalDate to) {
        // Collect all IDs: Complex + all its children (Zones)
        List<Integer> allIds = new ArrayList<>();
        allIds.add(complexId);
        allIds.addAll(partnerRepository.findIdsByParentId(complexId));

        List<ClassSchedule> schedules = scheduleRepository.findByPartnerIdInAndDateBetween(allIds, from, to);
        return mapBatch(schedules, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.PublicScheduleDto> getPublicSchedulesByPartner(
            Integer partnerId, LocalDate from, LocalDate to) {
        List<ClassSchedule> schedules = scheduleRepository.findByPartnerIdAndDateBetween(partnerId, from, to);
        return mapPublicBatch(schedules);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.PublicScheduleDto> getPublicSchedulesByClass(Integer classId) {
        return mapPublicBatch(scheduleRepository.findByClassId(classId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.PublicScheduleDto> getPublicSchedulesByComplex(
            Integer complexId, LocalDate from, LocalDate to) {
        List<Integer> allIds = new ArrayList<>();
        allIds.add(complexId);
        allIds.addAll(partnerRepository.findIdsByParentId(complexId));

        List<ClassSchedule> schedules = scheduleRepository.findByPartnerIdInAndDateBetween(allIds, from, to);
        return mapPublicBatch(schedules);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClassSchedule> getSchedulesByClass(Integer classId) {
        List<ClassSchedule> schedules = scheduleRepository.findByClassId(classId);
        if (schedules.isEmpty()) return schedules;
        Integer rootId = classRepository.findById(classId)
                .flatMap(c -> partnerRepository.findById(c.getPartnerId()))
                .map(Partner::resolveTenantRootId)
                .orElse(null);
        if (rootId == null) return schedules;
        // TC-B-04: expose the holiday a session falls on so the calendar can mark it
        // instead of leaving a normal-looking SCHEDULED row on a closed day.
        Map<LocalDate, String> holidays = new java.util.HashMap<>();
        schedules.stream().map(ClassSchedule::getDate).filter(Objects::nonNull)
                .map(LocalDate::getYear).distinct()
                .forEach(year -> holidayCalendar.list(rootId, year)
                        .forEach(h -> holidays.put(h.getHolidayDate(), h.getName())));
        schedules.forEach(s -> s.setHolidayName(s.getDate() == null ? null : holidays.get(s.getDate())));
        return schedules;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClassSchedule> getSchedulesByTeacher(Integer teacherId, LocalDate from, LocalDate to) {
        return scheduleRepository.findByTeacherIdAndDateBetween(teacherId, from, to);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByTeacherAndWeek(Integer teacherId, Integer rootTenantId, LocalDate weekStart, LocalDate weekEnd) {
        LocalDate[] dates = ResolveDateRange.resolveDateRange(weekStart, weekEnd);

        List<Integer> zoneIds = resolveTeacherEffectiveZoneIds(teacherId, rootTenantId);
        log.info("[APP-Teacher Schedule] teacherId={} rootTenantId={} → resolved zoneIds={} dateRange=[{}..{}]",
                teacherId, rootTenantId, zoneIds, dates[0], dates[1]);
        if (zoneIds.isEmpty()) return List.of();

        try {
            List<ClassSchedule> schedules = scheduleRepository.findByTeacherIdAndPartnerIdInAndDateRange(
                    teacherId, zoneIds, dates[0], dates[1]);
            log.info("[APP-Teacher Schedule] query returned {} schedules", schedules.size());

            return mapBatch(schedules, null);
        } catch (Exception ex) {
            log.error("[APP-Teacher Schedule] FAILED for teacherId={} rootTenantId={} zoneIds={}: {}",
                    teacherId, rootTenantId, zoneIds, ex.getMessage(), ex);
            throw ex;
        }
    }

    /**
     * Resolve danh sách zone IDs trong scope tenant của teacher (để truyền vào
     * query schedule/class).
     *
     * <p><b>WHY tách helper:</b> Sau refactor V20260514, {@code partnerId} mà
     * client (mobile app teacher / AttendanceController) truyền vào thực chất
     * là {@code rootTenantId} (id Complex/Center). Schedule/Class lưu ở
     * {@code cs.partnerId = zone leaf}. Phải expand root → list zone trước khi
     * query. Helper dùng chung bởi {@link #getSchedulesByTeacherAndWeek} và
     * {@link #getClassesForTeacher} (DRY).</p>
     *
     * <p><b>Logic hiện tại:</b> trả về {@code [rootTenantId] ∪ (zones con của
     * complex)}. KHÔNG filter qua {@code teacher_zone_assignments} junction:
     * <ul>
     *   <li>Quyền "teacher có được dạy zone này hay không" đã được enforce ở
     *       tầng admin khi gán {@code class.teacherId}. Schedule fetch chỉ
     *       cần match {@code cs.teacherId = teacherId} (đã có ở query SQL).</li>
     *   <li>Junction hiện tại được admin tạo thủ công qua trang
     *       {@code /admin/teacher-assignments}; nếu admin chỉ gán class mà
     *       chưa toggle assignment, junction sẽ rỗng → filter làm teacher
     *       không thấy lịch dù class đã gán.</li>
     *   <li>{@code partnerId IN :zones} chỉ là tenant-boundary guard (chống
     *       leak cross-complex), không phải permission gate.</li>
     * </ul>
     *
     * <p><b>Fallback:</b> Nếu {@code rootTenantId} không có zone con (data
     * legacy: teacher trỏ thẳng vào leaf partner trước migration V20260514),
     * trả {@code [rootTenantId]} — giữ backward-compat.</p>
     */
    private List<Integer> resolveTeacherEffectiveZoneIds(Integer teacherId, Integer rootTenantId) {
        if (rootTenantId == null) return List.of();

        List<Integer> childZoneIds = partnerRepository.findIdsByParentId(rootTenantId);

        // Legacy fallback: rootTenantId trỏ thẳng vào leaf zone (data cũ trước refactor).
        if (childZoneIds.isEmpty()) {
            return List.of(rootTenantId);
        }

        // WHY include rootTenantId trong IN list: phòng schedule legacy lưu
        // partnerId = complexId (chưa migrate xuống zone). Loại trừ chỉ là tốt
        // nhất + đảm bảo zero-empty regression.
        List<Integer> result = new ArrayList<>(childZoneIds.size() + 1);
        result.addAll(childZoneIds);
        result.add(rootTenantId);
        return result;
    }

    /**
     * Batch-map schedules → DTOs, pre-fetch attachments 1 query duy nhất.
     *
     * <p><b>WHY tách helper riêng:</b> Trước đây mỗi caller dùng pattern
     * {@code schedules.stream().map(cs -> mapToDto(cs, x))} — mapToDto gọi
     * {@code attachmentRepository.findByAttachableTypeAndAttachableId(...)}
     * cho TỪNG lesson. Với range mở rộng (Month view 42 ngày), N+1 explode
     * thành hàng ngàn queries.
     *
     * <p><b>Cách hoạt động:</b>
     * <ol>
     *   <li>Collect tất cả lessonId từ schedules → 1 Set</li>
     *   <li>1 query batch: {@code findByAttachableTypeAndAttachableIdIn(LESSON, lessonIds)}</li>
     *   <li>GroupBy attachableId → Map&lt;lessonId, List&lt;Attachment&gt;&gt;</li>
     *   <li>map từng schedule sang DTO, lookup O(1) trong map</li>
     * </ol>
     *
     * <p><b>Hiệu năng (estimate):</b> Trước = 1 + N×lessons queries.
     * Sau = 1 (schedules) + 1 (attachments) = 2 queries cho attachments domain.
     * Với 300 schedules × 3 lessons → từ ~900 queries còn 1.</p>
     */
    private List<KidsmoovResponses.ScheduleDto> mapBatch(
            List<ClassSchedule> schedules, Set<Integer> onlyStudentIds) {

        if (schedules == null || schedules.isEmpty()) {
            return List.of();
        }

        // (1) Collect distinct lesson IDs từ tất cả scheduleLessons
        // WHY HashSet: distinct + dedup, thứ tự không quan trọng vì sẽ map.
        Set<Integer> lessonIds = schedules.stream()
                .filter(cs -> cs.getScheduleLessons() != null)
                .flatMap(cs -> cs.getScheduleLessons().stream())
                .map(sl -> sl.getLesson() != null ? sl.getLesson().getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));

        // (2) Batch fetch attachments — 1 query thay vì N queries
        // WHY emptyMap khi ko có lessonId: tránh gọi DB với IN () gây error
        // ở 1 số JDBC driver.
        Map<Integer, List<Attachment>> attsByLessonId = lessonIds.isEmpty()
                ? Collections.emptyMap()
                : attachmentRepository
                    .findByAttachableTypeAndAttachableIdIn(AttachableType.LESSON, lessonIds)
                    .stream()
                    .collect(Collectors.groupingBy(Attachment::getAttachableId));

        // (3) Map từng schedule với attachments lookup O(1)
        return schedules.stream()
                .map(cs -> mapToDto(cs, onlyStudentIds, attsByLessonId))
                .collect(Collectors.toList());
    }

    /**
     * Map 1 ClassSchedule → ScheduleDto.
     *
     * <p><b>WHY signature mới có {@code attsByLessonId}:</b> Caller PHẢI batch-fetch
     * attachments trước (xem {@link #mapBatch}). Method này không tự fetch nữa
     * để loại bỏ N+1. Truyền {@code Map.of()} nếu thực sự không cần attachments.</p>
     */
    private KidsmoovResponses.ScheduleDto mapToDto(
            ClassSchedule cs,
            Set<Integer> onlyStudentIds,
            Map<Integer, List<Attachment>> attsByLessonId) {

        List<KidsmoovResponses.LessonDto> lessons = cs.getScheduleLessons() != null
                ? cs.getScheduleLessons().stream()
                    .filter(l -> l.getLesson() != null)
                    .map(l -> {
                        var lesson = l.getLesson();
                        // O(1) lookup thay vì DB query
                        var atts = attsByLessonId.getOrDefault(lesson.getId(), List.of()).stream()
                                .map(a -> new KidsmoovResponses.AttachmentDto(
                                        a.getId(), a.getFileUrl(), a.getFileType(), a.getDescription()))
                                .collect(Collectors.toList());

                        return new KidsmoovResponses.LessonDto(
                                lesson.getId(), cs.getId(), lesson.getCourseId(),
                                lesson.getTitle(), lesson.getContent(), atts
                        );
                    }).collect(Collectors.toList())
                : List.of();

        List<KidsmoovResponses.StudentDto> students = cs.getClassEntity() != null && cs.getClassEntity().getStudentClasses() != null
                ? cs.getClassEntity().getStudentClasses().stream()
                .filter(sc -> sc.getStudent() != null)
                .filter(sc -> onlyStudentIds == null || onlyStudentIds.contains(sc.getStudent().getId())) // parent view
                .map(sc -> {
                    var s = sc.getStudent();
                    return new KidsmoovResponses.StudentDto(
                            s.getId(), s.getParentId(), s.getRootTenantId(),
                            s.getFullName(), s.getGender() != null ? s.getGender().name() : null, s.getCccdForDisplay(),
                            s.getDateOfBirth(), s.getStatus(), s.getDescriptionJson(),
                            List.of() // Skip nested mapping to avoid recursion
                    );
                }).collect(Collectors.toList()) : List.of();

        return new KidsmoovResponses.ScheduleDto(
                cs.getId(), cs.getClassId(),
                cs.getClassEntity() != null ? cs.getClassEntity().getClassName() : "N/A",
                cs.getTeacherId(),
                cs.getTeacher() != null ? cs.getTeacher().getFullName() : "N/A",
                cs.getPartnerId(),
                cs.getPartner() != null ? cs.getPartner().getName() : "N/A",
                partnerAddressOf(cs.getPartner()),
                cs.getCourseId(),
                cs.getCourse() != null ? cs.getCourse().getTitle() : null,
                cs.getDate(), cs.getStartTime(), cs.getEndTime(),
                cs.getStatus() != null ? cs.getStatus().name() : null,
                cs.getScheduleLessons() != null ? cs.getScheduleLessons().stream()
                        .map(l -> new KidsmoovResponses.ScheduleLessonDto(l.getLessonId(), cs.getId()))
                        .collect(Collectors.toList()) : List.of(),
                lessons,
                students
        );
    }

    /** Địa chỉ hiện cho phụ huynh / giáo viên (P4.5): bản đồ trước, hồ sơ sau. */
    private static String partnerAddressOf(Partner partner) {
        if (partner == null) return null;
        if (partner.getMapAddress() != null && !partner.getMapAddress().isBlank()) return partner.getMapAddress();
        return partner.getAddress() != null && !partner.getAddress().isBlank() ? partner.getAddress() : null;
    }

    /**
     * Batch-map schedules → {@link KidsmoovResponses.PublicScheduleDto} cho public endpoints.
     *
     * <p><b>WHY tách khỏi {@link #mapBatch}:</b>
     * <ol>
     *   <li><b>Privacy:</b> Public DTO không có {@code studentList}. Compiler enforce
     *       không thể accidentally trả {@link KidsmoovResponses.StudentDto} ra public.</li>
     *   <li><b>Performance bonus:</b> Skip hoàn toàn việc đụng vào
     *       {@code cs.getClassEntity().getStudentClasses()} — loại bỏ N+1 lazy load
     *       còn sót lại sau khi đã fix attachments. Public endpoint giờ chạy với
     *       số query thực sự minimal.</li>
     * </ol>
     */
    private List<KidsmoovResponses.PublicScheduleDto> mapPublicBatch(List<ClassSchedule> schedules) {
        if (schedules == null || schedules.isEmpty()) {
            return List.of();
        }

        Set<Integer> lessonIds = schedules.stream()
                .filter(cs -> cs.getScheduleLessons() != null)
                .flatMap(cs -> cs.getScheduleLessons().stream())
                .map(sl -> sl.getLesson() != null ? sl.getLesson().getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));

        Map<Integer, List<Attachment>> attsByLessonId = lessonIds.isEmpty()
                ? Collections.emptyMap()
                : attachmentRepository
                    .findByAttachableTypeAndAttachableIdIn(AttachableType.LESSON, lessonIds)
                    .stream()
                    .collect(Collectors.groupingBy(Attachment::getAttachableId));

        return schedules.stream()
                .map(cs -> mapToPublicDto(cs, attsByLessonId))
                .collect(Collectors.toList());
    }

    /**
     * Map 1 ClassSchedule → PublicScheduleDto. KHÔNG đụng đến {@code studentClasses}
     * → không trigger lazy load → không leak PII và không tạo thêm query.
     */
    private KidsmoovResponses.PublicScheduleDto mapToPublicDto(
            ClassSchedule cs,
            Map<Integer, List<Attachment>> attsByLessonId) {

        List<KidsmoovResponses.LessonDto> lessons = cs.getScheduleLessons() != null
                ? cs.getScheduleLessons().stream()
                    .filter(l -> l.getLesson() != null)
                    .map(l -> {
                        var lesson = l.getLesson();
                        var atts = attsByLessonId.getOrDefault(lesson.getId(), List.of()).stream()
                                .map(a -> new KidsmoovResponses.AttachmentDto(
                                        a.getId(), a.getFileUrl(), a.getFileType(), a.getDescription()))
                                .collect(Collectors.toList());

                        return new KidsmoovResponses.LessonDto(
                                lesson.getId(), cs.getId(), lesson.getCourseId(),
                                lesson.getTitle(), lesson.getContent(), atts
                        );
                    }).collect(Collectors.toList())
                : List.of();

        return new KidsmoovResponses.PublicScheduleDto(
                cs.getId(), cs.getClassId(),
                cs.getClassEntity() != null ? cs.getClassEntity().getClassName() : "N/A",
                cs.getTeacherId(),
                cs.getTeacher() != null ? cs.getTeacher().getFullName() : "N/A",
                cs.getPartnerId(),
                cs.getPartner() != null ? cs.getPartner().getName() : "N/A",
                cs.getCourseId(),
                cs.getCourse() != null ? cs.getCourse().getTitle() : null,
                cs.getDate(), cs.getStartTime(), cs.getEndTime(),
                cs.getStatus() != null ? cs.getStatus().name() : null,
                cs.getScheduleLessons() != null ? cs.getScheduleLessons().stream()
                        .map(l -> new KidsmoovResponses.ScheduleLessonDto(l.getLessonId(), cs.getId()))
                        .collect(Collectors.toList()) : List.of(),
                lessons
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ScheduleDto> getSchedulesByParentAndDateRange(
            Integer parentId, Integer partnerId, LocalDate fromDate, LocalDate toDate) {

        // WHY normalize date range ở đây: mobile có thể gửi toDate < fromDate
        //      do timezone offset. ResolveDateRange handle edge case đó.
        LocalDate[] dates = ResolveDateRange.resolveDateRange(fromDate, toDate);

        // TC-C-02: lịch gồm cả lớp của con mà phụ huynh là người giám hộ phụ được quyền xem.
        List<Integer> viewable = guardianAccess.viewableStudentIds(parentId);
        List<ClassSchedule> schedules = viewable.isEmpty() ? List.of()
                : scheduleRepository.findByStudentIdsAndPartnerAndDateRange(viewable, partnerId, dates[0], dates[1]);

        // TC-C-07: studentList must include linked children too, not only the parent's own.
        return mapBatch(schedules, Set.copyOf(viewable));
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.ClassDetailDto> getClassesForTeacher(Integer teacherId, Integer rootTenantId, LocalDate weekStart, LocalDate weekEnd) {
        LocalDate[] dates = ResolveDateRange.resolveDateRange(weekStart, weekEnd);

        List<Integer> zoneIds = resolveTeacherEffectiveZoneIds(teacherId, rootTenantId);
        log.info("[APP-Teacher Classes] teacherId={} rootTenantId={} → zoneIds={} dateRange=[{}..{}]",
                teacherId, rootTenantId, zoneIds, dates[0], dates[1]);
        if (zoneIds.isEmpty()) return List.of();

        // Lớp có lịch trong cửa sổ ngày (giữ nguyên — để class detail/schedule dùng).
        java.util.LinkedHashSet<Integer> classIds = scheduleRepository.findByTeacherIdAndPartnerIdInAndDateRange(
                        teacherId, zoneIds, dates[0], dates[1])
                .stream().map(ClassSchedule::getClassId)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        log.info("[APP-Teacher Classes] distinct classIds from schedules: {}", classIds);

        // WHY union thêm lớp gán TRỰC TIẾP cho GV (theo teacherId, trong zone):
        //   Lớp mới tạo chưa xếp buổi nào → KHÔNG có ClassSchedule → bị thiếu ở
        //   màn "Lớp" dù GV đã được gán (chat group hiện vì dùng findByTeacherId).
        //   Gộp vào để màn Lớp = mọi lớp GV phụ trách, không phụ thuộc đã có lịch.
        classRepository.findByTeacherId(teacherId).stream()
                .filter(c -> zoneIds.contains(c.getPartnerId()))
                .map(ClassEntity::getId)
                .forEach(classIds::add);
        log.info("[APP-Teacher Classes] classIds after union assigned-classes: {}", classIds);

        if (classIds.isEmpty()) return List.of();

        // WHY .distinct() ở map: findByIdInWithStudents dùng LEFT JOIN FETCH
        //   collection studentClasses KHÔNG có SELECT DISTINCT → trả về 1 row
        //   per (class × student). Tại Java, List<ClassEntity> chứa entity
        //   duplicate. Mobile nhận về list lặp → hiển thị sai số class.
        List<ClassEntity> classes = classRepository.findByIdInWithStudents(new java.util.ArrayList<>(classIds));
        log.info("[APP-Teacher Classes] findByIdInWithStudents returned {} rows (may contain duplicates)",
                classes.size());

        return classes.stream()
                .distinct()
                .map(c -> new KidsmoovResponses.ClassDetailDto(
                        c.getId(), c.getTeacherId(), c.getClassName(), c.getPartnerId(), c.getNote(), c.getCapacity(),
                        c.getStudentClasses().stream()
                                .map(s -> new KidsmoovResponses.StudentClassBasicDto(s.getStudentId(), c.getId(), s.getRegistrationDate()))
                                .collect(Collectors.toList())
                ))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<KidsmoovResponses.StudentDto> getStudentsByClassIds(List<Integer> classIds, Integer partnerId) {
        if (classIds == null || classIds.isEmpty()) return List.of();

        // Lấy tất cả student-class mapping của các class này
        List<ClassEntity> classes = classRepository.findByIdInWithStudents(classIds);

        // Thu thập student duy nhất từ class mapping. Dòng đã rút/bảo lưu không còn trong lớp: bỏ khỏi roster, nếu không
        // điểm danh cả lớp có dòng của người ngoài lớp và bị từ chối.
        return classes.stream()
                .flatMap(c -> c.getStudentClasses().stream())
                .filter(sc -> !sc.isWithdrawn())
                .filter(sc -> sc.getStudent() != null)
                .map(sc -> sc.getStudent())
                .distinct() // Tránh trùng học sinh học nhiều class (nếu có)
                .filter(s -> partnerId == null || partnerId.equals(s.getRootTenantId()))
                .map(s -> new KidsmoovResponses.StudentDto(
                        s.getId(), s.getParentId(), s.getRootTenantId(),
                        s.getFullName(),
                        s.getGender() != null ? s.getGender().name() : null,
                        s.getCccdForDisplay(),
                        s.getDateOfBirth(),
                        s.getStatus(),
                        s.getDescriptionJson(),
                        s.getStudentClasses().stream()
                                .map(sc -> new KidsmoovResponses.StudentClassBasicDto(sc.getStudentId(), sc.getClassId(), sc.getRegistrationDate()))
                                .collect(Collectors.toList())
                ))
                .collect(Collectors.toList());
    }
}
