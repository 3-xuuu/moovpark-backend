package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateScheduleRequest;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.CreateWeeklyScheduleRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * ScheduleController — Unified controller cho tất cả schedule endpoints (web + app).
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY không dùng class-level {@code @RequestMapping}: vì path của web
 * ({@code /api/schedules/...}) khác prefix với path của app
 * ({@code /api/app/schedules/...}). Dùng method-level absolute path cho mỗi
 * endpoint giúp 1 controller phục vụ được cả 2 audience mà không phá URL cũ.</p>
 *
 * <p>WHY merge AppScheduleController vào đây: Cùng 1 domain business (Schedule),
 * dùng chung service — tách controller theo audience sẽ vi phạm DRY và gây
 * confusion khi debug.</p>
 *
 * <p>{@code @PreAuthorize} lớp = mặc định ĐỌC, gồm cả RECEPTION/SALES. 5 method GHI
 * (create/createWeekly/update/delete/deleteByWeek) override riêng, bỏ RECEPTION/SALES
 * (ROLE-AUDIT P0-13, 22/09/2026) — trước đây annotation lớp áp cho MỌI method, GHI và
 * ĐỌC không phân biệt được lễ tân/kinh doanh với học vụ/chủ trường.</p>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
@Tag(name = "Schedules", description = "Class schedule management — [APP] mobile, [WEB] web portal, [BOTH] shared")
public class ScheduleController {

    private final ScheduleService scheduleService;
    private final TeacherRepository teacherRepository;
    private final AppIdentityGuard identityGuard;
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final CourseRepository courseRepository;
    private final com.moovpark.moovparkbackend.services.MakeupService makeupService;
    private final StudentRepository studentRepository;

    /**
     * Giới hạn tối đa cho range của các endpoint PUBLIC (không yêu cầu auth).
     *
     * <p><b>WHY 60 ngày:</b> Frontend Month view (calendar grid 6×7) cần fetch 42 ngày;
     * 60 ngày cho phép buffer cho future use-case (vd: compare 2 months) mà vẫn
     * chặn được attacker query range vô lý (10 năm) gây DB overload.</p>
     *
     * <p><b>WHY clamp thay vì throw 400:</b> Endpoint public ưu tiên availability —
     * silent clamp giúp client legacy không bị break, FE không phải handle error
     * state riêng. Strict validation thuộc về endpoint authenticated.</p>
     */
    private static final int MAX_PUBLIC_RANGE_DAYS = 60;

    /**
     * Resolve teacherId cho [APP] endpoint: nếu caller là TEACHER thì bắt buộc
     * dùng teacherId của chính họ (từ JWT), bỏ qua param từ client.
     *
     * WHY enforce server-side thay vì tin param: client có thể gửi bất kỳ teacherId
     * nào → Teacher A xem được lịch/lớp của Teacher B. Teacher-web tránh được vì
     * resolve từ JWT; mobile truyền param nên phải guard ở đây.
     * WHY admin role vẫn dùng requestedId: CENTER/COMPLEX/ACADEMIC cần xem lịch
     * của bất kỳ GV nào trong tenant để manage — đây là use-case hợp lệ.
     */
    private Integer resolveTeacherIdForApp(User user, Integer requestedId) {
        if (user == null) return requestedId;
        boolean isTeacher = user.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TEACHER"));
        if (!isTeacher) return requestedId;
        return teacherRepository.findByUserId(user.getId())
                .map(t -> t.getId())
                .orElseThrow(() -> new ForbiddenException("Teacher profile not found."));
    }

    /**
     * Helper: chuẩn hoá date range cho public endpoint — fallback default,
     * swap nếu inverted, clamp nếu vượt {@link #MAX_PUBLIC_RANGE_DAYS}.
     *
     * <p><b>WHY tách helper:</b> 2 endpoint public ({@code by-partner}, {@code by-complex})
     * dùng cùng pattern → DRY. Đặt private static để không leak ra class khác,
     * tuân thủ encapsulation.</p>
     */
    private static LocalDate[] normalizePublicRange(LocalDate from, LocalDate to) {
        LocalDate fromDate = from != null ? from : LocalDate.now().minusDays(7);
        LocalDate toDate = to != null ? to : LocalDate.now().plusDays(7);

        // Swap nếu inverted — tránh DB query rỗng vô nghĩa do client bug
        if (fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }

        // Clamp upper bound — bảo vệ DB khỏi range vô lý từ unauth caller
        if (ChronoUnit.DAYS.between(fromDate, toDate) > MAX_PUBLIC_RANGE_DAYS) {
            toDate = fromDate.plusDays(MAX_PUBLIC_RANGE_DAYS);
        }

        return new LocalDate[] { fromDate, toDate };
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [WEB] Tạo 1 buổi học.
     */
    @Operation(summary = "[WEB] Create a single class schedule")
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
    @PostMapping("/api/schedules")
    public ResponseEntity<?> createSchedule(@Valid @RequestBody CreateScheduleRequest request,
                                            @AuthenticationPrincipal User user) {
        assertPartnerWritable(user, request.partnerId());
        assertClassInScope(user, request.classId());
        assertCourseInScope(user, request.courseId());
        if (request.teacherId() != null) assertTeacherInScope(user, request.teacherId());
        var requestedClass = classRepository.findById(request.classId()).orElseThrow();
        if (!request.partnerId().equals(requestedClass.getPartnerId())) {
            throw new ForbiddenException("Schedule partner must match the class owner.");
        }
        try {
            var schedule = scheduleService.createSchedule(
                    request.teacherId(), request.classId(), request.courseId(), request.partnerId(),
                    request.date(), request.startTime(), request.endTime(), request.lessonIds());
            if (schedule.getHolidayName() != null) {
                // TC-B-04: created, but the day is a center holiday — the web shows this as a warning, not an error.
                return ResponseEntity.ok(Map.of("success", true, "data", schedule, "warnings", List.of(Map.of(
                        "code", "SESSION_ON_HOLIDAY", "holidayName", schedule.getHolidayName(),
                        "date", schedule.getDate().toString()))));
            }
            return ResponseEntity.ok(Map.of("success", true, "data", schedule));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (com.moovpark.moovparkbackend.exceptions.ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Có mã HTTP riêng (403/400): để GlobalExceptionHandler xử lý, không gói thành 500.
            throw ex;
        } catch (Exception ex) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Server error: " + ex.getMessage()));
        }
    }

    /**
     * [WEB] Tạo lịch lặp theo tuần.
     */
    @Operation(summary = "[WEB] Create recurring weekly schedules")
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
    @PostMapping("/api/schedules/weekly")
    public ResponseEntity<?> createWeekly(@Valid @RequestBody CreateWeeklyScheduleRequest request,
                                          @AuthenticationPrincipal User user) {
        assertPartnerWritable(user, request.partnerId());
        request.items().forEach(item -> {
            assertClassInScope(user, item.classId());
            assertCourseInScope(user, item.courseId());
            if (item.teacherId() != null) assertTeacherInScope(user, item.teacherId());
            var requestedClass = classRepository.findById(item.classId()).orElseThrow();
            if (!request.partnerId().equals(requestedClass.getPartnerId())) {
                throw new ForbiddenException("Weekly schedule partner must match every class owner.");
            }
        });
        try {
            var schedules = scheduleService.createWeeklySchedule(request);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", schedules.size() + " schedules created.",
                    "data", schedules));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (com.moovpark.moovparkbackend.exceptions.ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Có mã HTTP riêng (403/400): để GlobalExceptionHandler xử lý, không gói thành 500.
            throw ex;
        } catch (Exception ex) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Server error: " + ex.getMessage()));
        }
    }

    @Operation(summary = "[WEB] Update schedule (time, teacher, status)")
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
    @PatchMapping("/api/schedules/{id}")
    public ResponseEntity<?> updateSchedule(
            @PathVariable Integer id,
            @Valid @RequestBody KidsmoovRequests.UpdateScheduleRequest request,
            @AuthenticationPrincipal User user) {
        assertScheduleWritable(user, id);
        if (request.teacherId() != null) assertTeacherInScope(user, request.teacherId());
        try {
            var updated = scheduleService.updateSchedule(id, request);
            return ResponseEntity.ok(Map.of("success", true, "data", updated));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (com.moovpark.moovparkbackend.exceptions.ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Có mã HTTP riêng (403/400): để GlobalExceptionHandler xử lý, không gói thành 500.
            throw ex;
        } catch (Exception ex) {
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Server error: " + ex.getMessage()));
        }
    }

    @Operation(summary = "[WEB] Delete a single schedule")
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
    @DeleteMapping("/api/schedules/{id}")
    public ResponseEntity<?> deleteSchedule(@PathVariable Integer id,
                                            @AuthenticationPrincipal User user) {
        try {
            assertScheduleWritable(user, id);
            scheduleService.deleteSchedule(id);
            return ResponseEntity.ok(Map.of("success", true, "message", "Deleted successfully"));
        } catch (com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "[WEB] Bulk delete schedules by week and class")
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
    @DeleteMapping("/api/schedules/by-week")
    public ResponseEntity<?> deleteSchedulesByWeek(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam Integer classId,
            @AuthenticationPrincipal User user) {
        assertClassWritable(user, classId);
        scheduleService.deleteSchedulesByWeek(from, to, classId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Bulk delete successful"));
    }

    /**
     * [WEB] Lấy schedule theo partner + khoảng ngày. Dùng cho trang quản lý lịch ở web portal.
     */
    @Operation(summary = "[WEB] Get schedules by partner and date range")
    @GetMapping("/api/schedules/by-partner/{partnerId}")
    public ResponseEntity<?> getByPartner(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {

        assertPartnerInScope(user, partnerId);

        LocalDate fromDate = from != null ? from : LocalDate.now().minusDays(7);
        LocalDate toDate = to != null ? to : LocalDate.now().plusDays(30);

        var schedules = scheduleService.getSchedulesByPartner(partnerId, fromDate, toDate);
        return ResponseEntity.ok(schedules);
    }

    /**
     * [PUBLIC] Lấy schedule theo partner cho landing page.
     */
    @Operation(summary = "[PUBLIC] Get schedules by partner for public view")
    @GetMapping("/api/public/schedules/by-partner/{partnerId}")
    @PreAuthorize("permitAll()")
    public ResponseEntity<?> getPublicByPartner(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        LocalDate[] range = normalizePublicRange(from, to);
        // WHY getPublicSchedulesByPartner thay vì getSchedulesByPartner:
        // Return type PublicScheduleDto KHÔNG có studentList → không leak PII.
        var schedules = scheduleService.getPublicSchedulesByPartner(partnerId, range[0], range[1]);
        return ResponseEntity.ok(schedules);
    }

    /**
     * [PUBLIC] Lấy schedule gộp cho cả Complex (bao gồm các Zone con).
     */
    @Operation(summary = "[PUBLIC] Get aggregated schedules for a Complex and its sub-zones")
    @GetMapping("/api/public/schedules/by-complex/{complexId}")
    @PreAuthorize("permitAll()")
    public ResponseEntity<?> getPublicByComplex(
            @PathVariable Integer complexId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        LocalDate[] range = normalizePublicRange(from, to);
        // WHY getPublicSchedulesByComplex: type-safe enforcement không leak PII.
        var schedules = scheduleService.getPublicSchedulesByComplex(complexId, range[0], range[1]);
        return ResponseEntity.ok(schedules);
    }

    /**
     * [WEB] Lấy schedule theo class.
     */
    @Operation(summary = "[WEB] Get schedules for a class")
    @GetMapping("/api/schedules/by-class/{classId}")
    // WHY permitAll: @PreAuthorize cấp class chỉ cho staff nên chặn anonymous (403) TRƯỚC khi
    // vào method, dù URL đã nằm trong PUBLIC_GET_ENDPOINTS. Phân quyền thật nằm trong body:
    // anonymous nhận DTO không PII, user đăng nhập vẫn qua assertClassInScope.
    @PreAuthorize("permitAll()")
    public ResponseEntity<?> getByClass(@PathVariable Integer classId,
                                        @AuthenticationPrincipal User user) {
        // TC-J-267: contract is public for the class timetable; anonymous gets the
        // PII-safe DTO, authenticated staff keep the full row they edit.
        // Non-staff (PARENT/TEACHER...) used to be rejected by the class-level role check; keep them
        // on the PII-safe DTO so permitAll does not widen them to full schedule rows.
        boolean staff = user != null && user.getRoles() != null && user.getRoles().stream()
                .anyMatch(r -> java.util.Set.of(UserRole.CENTER, UserRole.COMPLEX, UserRole.PARTNER,
                        UserRole.RECEPTION, UserRole.SALES, UserRole.ACADEMIC).contains(r));
        if (!staff) return ResponseEntity.ok(scheduleService.getPublicSchedulesByClass(classId));
        assertClassInScope(user, classId);
        return ResponseEntity.ok(scheduleService.getSchedulesByClass(classId));
    }

    /**
     * [WEB] Lấy schedule theo teacher + date range.
     */
    @Operation(summary = "[WEB] Get schedules for a teacher")
    @GetMapping("/api/schedules/by-teacher/{teacherId}")
    public ResponseEntity<?> getByTeacher(
            @PathVariable Integer teacherId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        assertTeacherInScope(user, teacherId);
        return ResponseEntity.ok(scheduleService.getSchedulesByTeacher(teacherId, from, to));
    }

    /**
     * [BOTH] Lesson list của 1 course — dùng cho form tạo lịch (web) và hiển thị
     * thông tin buổi học (app).
     */
    @Operation(summary = "[BOTH] Get lessons by course")
    @GetMapping("/api/schedules/lessons/{courseId}")
    public ResponseEntity<?> getLessonsByCourse(@PathVariable Integer courseId,
                                                @AuthenticationPrincipal User user) {
        assertCourseInScope(user, courseId);
        return ResponseEntity.ok(scheduleService.getLessonsByCourse(courseId));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Teacher] Lịch tuần hiện tại của giáo viên (dùng mặc định week-of-today).
     * <p>WHY fix week-of-today trong controller: đơn giản hoá client mobile
     * không phải tính ngày. Nếu cần filter custom sẽ thêm param {@code from/to}.</p>
     */
    @Operation(summary = "[APP] Get schedules for teacher (current-week default; optional date range)")
    @GetMapping("/api/app/schedules")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<?> getAppSchedulesForTeacher(
            @RequestParam Integer teacherId,
            @RequestParam Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        // WHY fallback current-week khi ko truyền dates: giữ backward-compat cho caller cũ
        //   chỉ gửi teacherId+partnerId. Mobile mới sẽ gửi fromDate/toDate để điều hướng tuần.
        LocalDate start = fromDate;
        LocalDate end = toDate;
        if (start == null || end == null) {
            LocalDate today = LocalDate.now();
            start = today.minusDays(today.getDayOfWeek().getValue() % 7);
            end = start.plusDays(6);
        }

        Integer resolvedTeacherId = resolveTeacherIdForApp(user, teacherId);
        Integer resolvedPartnerId = resolveAppTeacherPartner(user, resolvedTeacherId, partnerId);
        var schedules = scheduleService.getSchedulesByTeacherAndWeek(resolvedTeacherId, resolvedPartnerId, start, end);
        return ResponseEntity.ok(schedules);
    }

    /**
     * [APP - Teacher] Danh sách class của giáo viên trong tuần hiện tại.
     */
    @Operation(summary = "[APP] Get classes for teacher (current-week default; optional date range)")
    @GetMapping("/api/app/schedules/classes")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<?> getAppClassesForTeacher(
            @RequestParam Integer teacherId,
            @RequestParam Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        LocalDate start = fromDate;
        LocalDate end = toDate;
        if (start == null || end == null) {
            LocalDate today = LocalDate.now();
            start = today.minusDays(today.getDayOfWeek().getValue() % 7);
            end = start.plusDays(6);
        }

        Integer resolvedTeacherId = resolveTeacherIdForApp(user, teacherId);
        Integer resolvedPartnerId = resolveAppTeacherPartner(user, resolvedTeacherId, partnerId);
        var classes = scheduleService.getClassesForTeacher(resolvedTeacherId, resolvedPartnerId, start, end);
        return ResponseEntity.ok(classes);
    }

    /**
     * [APP - Teacher] Học sinh trong các class đã chỉ định.
     */
    @Operation(summary = "[APP] Get students in specified classes")
    @GetMapping("/api/app/schedules/students")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<?> getAppStudentsInClasses(@RequestParam List<Integer> classIds,
                                                     @RequestParam Integer partnerId,
                                                     @RequestParam(required = false) Integer scheduleId,
                                                     @AuthenticationPrincipal User user) {
        Integer effectivePartnerId = partnerId;
        if (isTeacher(user)) {
            var teacher = teacherRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new ForbiddenException("Teacher profile not found."));
            effectivePartnerId = teacher.getRootTenantId();
            classRepository.findAllById(classIds); // nạp trước cả lô → findById trong vòng lặp trúng cache
            for (Integer classId : classIds) {
                var clazz = classRepository.findById(classId)
                        .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
                if (!teacher.getId().equals(clazz.getTeacherId())
                        && !scheduleRepository.existsByClassIdAndTeacherId(classId, teacher.getId())) {
                    throw new ForbiddenException("Teachers may only view students in their assigned classes.");
                }
            }
        } else {
            for (Integer classId : classIds) assertClassInScope(user, classId);
            assertPartnerInScope(user, partnerId);
        }
        var students = new java.util.ArrayList<>(scheduleService.getStudentsByClassIds(classIds, effectivePartnerId));
        if (scheduleId != null) {
            var schedule = scheduleRepository.findById(scheduleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Schedule not found: " + scheduleId));
            if (!classIds.contains(schedule.getClassId())) {
                throw new ForbiddenException("Schedule is outside the requested classes.");
            }
            var known = students.stream().map(com.moovpark.moovparkbackend.dto.response.KidsmoovResponses.StudentDto::id)
                    .collect(java.util.stream.Collectors.toSet());
            for (Integer studentId : makeupService.bookedStudentIds(scheduleId)) {
                if (!known.add(studentId)) continue;
                var s = studentRepository.findById(studentId).orElse(null);
                if (s == null || (effectivePartnerId != null && !effectivePartnerId.equals(s.getRootTenantId()))) continue;
                students.add(new com.moovpark.moovparkbackend.dto.response.KidsmoovResponses.StudentDto(
                        s.getId(), s.getParentId(), s.getRootTenantId(), s.getFullName(),
                        s.getGender() == null ? null : s.getGender().name(), s.getCccdForDisplay(), s.getDateOfBirth(),
                        s.getStatus(), s.getDescriptionJson(), java.util.List.of()));
            }
        }
        return ResponseEntity.ok(students);
    }

    /**
     * [APP - Parent] Lịch học của tất cả con của 1 phụ huynh, trong khoảng ngày.
     * <p>Thay thế endpoint .NET cũ {@code /api/Kidsmoov/schedules/weekly-schedule}
     * mà mobile đang gọi sai. Client truyền parentId + partnerId + date range.</p>
     */
    // WHY override @PreAuthorize: class-level chi cho staff/admin role. Mobile
    // app_family login voi role PARENT — phai explicitly grant. Khong thi 403
    // → GlobalExceptionHandler unwrap thanh 500 → mobile crash splash.
    @PreAuthorize("hasRole('PARENT')")
    @Operation(summary = "[APP] Get schedules for a parent (all enrolled children's classes)")
    @GetMapping("/api/app/schedules/for-parent")
    public ResponseEntity<?> getAppSchedulesForParent(
            @RequestParam Integer parentId,
            @RequestParam Integer partnerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        var parent = identityGuard.requireParent(user, parentId);
        var schedules = scheduleService.getSchedulesByParentAndDateRange(
                parent.getId(), parent.getPartnerId(), fromDate, toDate);
        return ResponseEntity.ok(schedules);
    }

    private boolean isTeacher(User user) {
        return user != null && user.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TEACHER".equals(a.getAuthority()));
    }

    private void assertPartnerInScope(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Schedule resource is outside your tenant scope.");
        }
    }

    private void assertClassInScope(User user, Integer classId) {
        var clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        assertPartnerInScope(user, clazz.getPartnerId());
    }

    private void assertCourseInScope(User user, Integer courseId) {
        var course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        assertPartnerInScope(user, course.getPartnerId());
    }

    private void assertScheduleInScope(User user, Integer scheduleId) {
        var schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found: " + scheduleId));
        assertPartnerInScope(user, schedule.getPartnerId());
    }

    /**
     * GHI lịch: trong phạm vi, cộng luật P4.3 (§11.3 luật 3) — người ở root chỉ XEM lịch của đơn vị
     * do đối tác vận hành. Mọi endpoint ghi lịch đều chỉ mở cho vai trò admin (không có giáo viên).
     */
    private void assertPartnerWritable(User user, Integer partnerId) {
        assertPartnerInScope(user, partnerId);
        var context = callerContextService.resolve(user);
        operatingUnitService.assertRootMayOperate(context.isRootNode() && context.persona().isTenant(), partnerId);
    }

    private void assertClassWritable(User user, Integer classId) {
        var clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        assertPartnerWritable(user, clazz.getPartnerId());
    }

    private void assertScheduleWritable(User user, Integer scheduleId) {
        var schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found: " + scheduleId));
        assertPartnerWritable(user, schedule.getPartnerId());
    }

    private void assertTeacherInScope(User user, Integer teacherId) {
        var teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found: " + teacherId));
        var context = callerContextService.resolve(user);
        if (teacher.getRootTenantId() == null || !teacher.getRootTenantId().equals(context.rootId())) {
            throw new ForbiddenException("Teacher is outside your tenant scope.");
        }
    }

    private Integer resolveAppTeacherPartner(User user, Integer teacherId, Integer requestedPartnerId) {
        if (isTeacher(user)) {
            return teacherRepository.findById(teacherId)
                    .map(t -> t.getRootTenantId())
                    .orElseThrow(() -> new ForbiddenException("Teacher profile not found."));
        }
        assertPartnerInScope(user, requestedPartnerId);
        assertTeacherInScope(user, teacherId);
        return requestedPartnerId;
    }
}
