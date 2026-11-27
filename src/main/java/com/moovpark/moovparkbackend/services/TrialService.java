package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AdmissionRequests.PublicTrialBookingRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiTrialBookingRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiTrialBookingResponse;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.PublicTrialBookingResult;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.TrialBookingDto;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.TrialSlot;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TrialBooking;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.1, Q8): một lead vào MỘT BUỔI THẬT của lớp bật {@code allow_trial}, chiếm
 * một chỗ của buổi đó. Sau buổi, giáo viên điểm danh và ghi nhận xét ngắn + đề xuất khoá; nhận xét ở lại lead, không vào học bạ.
 *
 * <p>Đặt học thử đưa lead tới HỌC THỬ. Không đến thì nhắc SALES gọi lại. Chưa có thẻ vào một lần ở cổng: lượt học thử dựa
 * vào danh sách của giáo viên. Tham số mặc định theo code cho tới khi có chính sách học vụ theo trung tâm (H3).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TrialService {

    private final TrialBookingRepository bookingRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final CourseRepository courseRepository;
    private final PartnerRepository partnerRepository;
    private final LeadRepository leadRepository;
    private final LeadService leadService;
    private final LeadFunnelService funnel;
    private final SeatWaitlistService seatWaitlistService;
    private final ClassOccupancyService classOccupancy;
    private final AdmissionAccess access;
    private final PublicWebsitePolicy publicWebsitePolicy;
    private final TenantClock clock;
    private final AdmissionNotifier notifier;
    private final MoovPassKeyRepository keyRepository;
    private final QRCodeService qrCodeService;
    private final AcademicPolicyService academicPolicies;
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;

    private static final int LIST_LIMIT = 500;

    /** Số lượt học thử còn sống tối đa mỗi lead (0 = không giới hạn). */
    @Value("${app.trial.max-per-lead:1}")
    private int maxPerLead;

    /** Chỉ cho đặt trước ngần này ngày. */
    @Value("${app.trial.window-days:30}")
    private int windowDays;

    /** Lượt học thử có tính vào sĩ số của buổi không. */
    @Value("${app.trial.counts-capacity:true}")
    private boolean countsCapacity;

    // ───────────────────────────── lớp bật học thử ─────────────────────────────

    /** Bật / tắt học thử cho lớp. Tắt khi đã có lượt đặt còn sống thì từ chối: huỷ các lượt đó trước. */
    @Transactional
    public void setAllowTrial(Integer classId, boolean allow, Integer rootTenantId, Integer branchId) {
        ClassEntity clazz = classRepository.findByIdForUpdate(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        if (!rootTenantId.equals(rootOf(clazz.getPartnerId())) || (branchId != null && branchId != clazz.getPartnerId())) {
            throw new ResourceNotFoundException("Class not found.");
        }
        if (!allow && clazz.isAllowTrial()) {
            boolean live = scheduleRepository.findByClassId(classId).stream()
                    .anyMatch(s -> bookingRepository.findByClassScheduleIdOrderByIdAsc(s.getId()).stream()
                            .anyMatch(b -> b.getStatus() == TrialBookingStatus.BOOKED));
            if (live) {
                throw new BusinessException("TRIAL_BOOKINGS_EXIST", "Cancel the upcoming trial bookings of this class first.");
            }
        }
        clazz.setAllowTrial(allow);
        classRepository.save(clazz);
    }

    // ───────────────────────────── buổi còn nhận học thử ─────────────────────────────

    /** @param branchId null = cả cây của trung tâm mẹ; khác null = chỉ node đó */
    @Transactional(readOnly = true)
    public List<TrialSlot> slots(Integer rootTenantId, Integer branchId, Integer courseId) {
        // Buổi học lưu giờ treo tường của trung tâm: so với giờ của trung tâm, không phải giờ máy chủ (UTC).
        LocalDate today = clock.today(rootTenantId);
        LocalDateTime now = clock.now(rootTenantId);
        List<TrialSlot> out = new ArrayList<>();
        int effectiveWindow = academicPolicies.intValue(rootTenantId, branchId, courseId,
                "admissions", "trialWindowDays", windowDays);
        for (ClassSchedule s : scheduleRepository.findTrialCandidates(
                rootTenantId, branchId, courseId, today, today.plusDays(effectiveWindow))) {
            if (!startOf(s).isAfter(now)) continue;
            Integer left = seatsLeft(s, s.getClassEntity());
            if (left != null && left <= 0) continue;
            out.add(slotOf(s, s.getClassEntity(), left));
        }
        return out;
    }

    // ───────────────────────────── đặt / huỷ ─────────────────────────────

    /** Lead đã được caller kiểm quyền ghi (LeadService#writableLead). */
    @Transactional
    public TrialBookingDto book(Lead lead, Integer scheduleId, Integer actorUserId, Integer actorStaffId) {
        if (lead.getStage() == LeadStage.LOST) {
            throw new BusinessException("LEAD_LOST", "This lead is marked lost. Reopen it before booking a trial.");
        }
        if (lead.getEnrolledAt() != null) {
            throw new BusinessException("LEAD_ENROLLED", "This child is already enrolled.");
        }
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        ClassEntity clazz = classRepository.findByIdForUpdate(schedule.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer rootId = rootOf(clazz.getPartnerId());
        Integer branchId = clazz.getPartnerId() == rootId ? null : clazz.getPartnerId();
        if (!rootId.equals(rootOf(lead.getAssignedPartnerId()))) {
            throw new ResourceNotFoundException("Schedule not found.");
        }
        if (!clazz.isAllowTrial() || !clazz.isAcceptingEnrollments()) {
            throw new BusinessException("TRIAL_NOT_ALLOWED", "This class does not accept trial students.");
        }
        if (!academicPolicies.boolValue(rootId, branchId, clazz.getCourseId(), "admissions", "trialEnabled", true)) {
            throw new BusinessException("TRIAL_DISABLED", "Trial classes are disabled by the academic policy.");
        }
        if (schedule.getStatus() != null && schedule.getStatus() != ScheduleStatus.SCHEDULED) {
            throw new BusinessException("TRIAL_SESSION_UNAVAILABLE", "This session is not open for a trial.");
        }
        if (!startOf(schedule).isAfter(clock.now(clazz.getPartnerId()))) {
            throw new BusinessException("TRIAL_SESSION_STARTED", "This session has already started.");
        }
        int effectiveWindow = academicPolicies.intValue(rootId, branchId, clazz.getCourseId(),
                "admissions", "trialWindowDays", windowDays);
        if (schedule.getDate().isAfter(clock.today(clazz.getPartnerId()).plusDays(effectiveWindow))) {
            throw new BusinessException("TRIAL_TOO_FAR", "Trials can be booked up to " + effectiveWindow + " days ahead.");
        }
        if (bookingRepository.existsByLeadIdAndClassScheduleIdAndStatusIn(lead.getId(), scheduleId,
                List.of(TrialBookingStatus.BOOKED, TrialBookingStatus.ATTENDED, TrialBookingStatus.CONVERTED))) {
            throw new BusinessException("TRIAL_ALREADY_BOOKED", "This child already has a trial in this session.");
        }
        int effectiveMax = academicPolicies.intValue(rootId, branchId, clazz.getCourseId(),
                "admissions", "trialMaxPerLead", maxPerLead);
        if (effectiveMax > 0 && bookingRepository.countUsedByLead(lead.getId()) >= effectiveMax) {
            throw new BusinessException("TRIAL_LIMIT", "This child has already used the free trial.");
        }
        Integer left = seatsLeft(schedule, clazz);
        if (left != null && left <= 0) {
            throw new BusinessException("CLASS_FULL", "This session has no free seat.");
        }
        TrialBooking booking = bookingRepository.save(TrialBooking.builder()
                .rootTenantId(rootId).partnerId(clazz.getPartnerId()).leadId(lead.getId())
                .classId(clazz.getId()).classScheduleId(schedule.getId()).createdByUserId(actorUserId).build());
        issueEntryPass(booking, lead);
        funnel.advance(lead, LeadStage.TRIAL, actorStaffId,
                "A trial was booked in " + clazz.getClassName() + " on " + schedule.getDate() + ".");
        notifier.trialBooked(lead, clazz, schedule);
        log.info("Trial booked: id={}, lead={}, schedule={}", booking.getId(), lead.getId(), scheduleId);
        return toDto(booking, lead, schedule, clazz);
    }

    /**
     * Phụ huynh tự đặt từ website / chat: tạo lead mới (nguồn web) rồi đặt. Lead về đúng node của lớp. Website tạm ngưng thì
     * không nhận (cùng luật với form lead công khai).
     */
    @Transactional
    public PublicTrialBookingResult bookPublic(String slug, PublicTrialBookingRequest req) {
        ClassSchedule schedule = scheduleRepository.findById(req.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        ClassEntity clazz = classRepository.findById(schedule.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Partner root = publicWebsitePolicy.requireOpenPublicSite(slug);
        if (!root.getId().equals(rootOf(clazz.getPartnerId()))) throw new ResourceNotFoundException("Schedule not found.");
        if ((req.parentPhone() == null || req.parentPhone().isBlank()) && (req.parentEmail() == null || req.parentEmail().isBlank())) {
            throw new BusinessException("CONTACT_REQUIRED", "Enter a phone number or an email so the school can reach you.");
        }
        Integer branchId = clazz.getPartnerId() == root.getId() ? null : clazz.getPartnerId();
        Integer leadId = leadService.submitPublicLead(slug, PublicLeadRequest.builder()
                .parentName(req.parentName()).parentPhone(req.parentPhone()).parentEmail(req.parentEmail())
                .childName(req.childName()).source("WEB_FORM").note(req.note())
                .interests("Trial class").branchId(branchId).build());
        Lead lead = leadRepository.findById(leadId).orElseThrow();
        TrialBookingDto booking = book(lead, req.scheduleId(), null, null);
        return new PublicTrialBookingResult(booking.id(),
                slotOf(schedule, clazz, seatsLeft(schedule, clazz)), booking.entryPassCode(), booking.entryPassQr());
    }

    /**
     * Tool {@code book_trial} của Moov AI: giữ lead của chính chat này (hoặc tạo mới, gộp theo SĐT / email trong 7 ngày như
     * {@code create_lead}) rồi đặt chỗ. Cùng transaction: đặt chỗ lỗi thì không để lại lead mồ côi do lượt này tạo ra.
     */
    @Transactional
    public AiTrialBookingResponse bookFromAi(AiTrialBookingRequest req) {
        ClassSchedule schedule = scheduleRepository.findById(req.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        ClassEntity clazz = classRepository.findById(schedule.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Partner node = partnerRepository.findById(req.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + req.partnerId()));
        // Buổi phải thuộc trung tâm mà chat đang phục vụ; chat của chi nhánh chỉ đặt vào lớp của chi nhánh đó.
        Integer nodeRoot = node.resolveTenantRootId();
        boolean branchChat = !node.getId().equals(nodeRoot);
        if (!nodeRoot.equals(rootOf(clazz.getPartnerId())) || (branchChat && node.getId() != clazz.getPartnerId())) {
            throw new ResourceNotFoundException("Schedule not found.");
        }
        String summary = req.summary() == null || req.summary().isBlank()
                ? "The parent asked to book a trial class in " + clazz.getClassName() + " on " + schedule.getDate() + "."
                : req.summary().strip();
        var lead = leadService.submitFromAi(new AiIntakeRequests.AiLeadRequest(req.partnerId(), req.chatId(), req.leadId(),
                req.parentName(), req.parentPhone(), req.parentEmail(), req.childAge(), null,
                req.interests() == null || req.interests().isBlank() ? "Trial class" : req.interests(), null, null,
                summary, "HOT"));
        Lead entity = leadRepository.findById(lead.leadId()).orElseThrow();
        TrialBookingDto booking = book(entity, req.scheduleId(), null, null);
        return new AiTrialBookingResponse(entity.getId(), lead.updated(), booking.id(), clazz.getClassName(),
                schedule.getDate(), schedule.getStartTime(), schedule.getEndTime());
    }

    @Transactional
    public TrialBookingDto cancel(Integer bookingId, User user) {
        TrialBooking booking = loadForRecord(bookingId, user);
        if (booking.getStatus() != TrialBookingStatus.BOOKED) {
            throw new BusinessException("TRIAL_NOT_BOOKED", "Only an upcoming trial can be cancelled.");
        }
        booking.setStatus(TrialBookingStatus.CANCELLED);
        bookingRepository.save(booking);
        keyRepository.findByTrialBookingId(bookingId).ifPresent(pass -> {
            pass.revoke("TRIAL_CANCELLED");
            keyRepository.save(pass);
        });
        return toDto(booking);
    }

    // ───────────────────────────── sau buổi học thử ─────────────────────────────

    /** Điểm danh buổi thử: đến hoặc vắng. Vắng thì nhắc SALES gọi lại; chỉ ghi được từ lúc buổi bắt đầu. */
    @Transactional
    public TrialBookingDto markAttendance(Integer bookingId, TrialBookingStatus status, User user) {
        if (status != TrialBookingStatus.ATTENDED && status != TrialBookingStatus.NO_SHOW) {
            throw new BusinessException("TRIAL_BAD_STATUS", "Attendance must be ATTENDED or NO_SHOW.");
        }
        TrialBooking booking = loadForRecord(bookingId, user);
        if (booking.getStatus() == TrialBookingStatus.CANCELLED || booking.getStatus() == TrialBookingStatus.CONVERTED) {
            throw new BusinessException("TRIAL_NOT_OPEN", "This trial can no longer be changed.");
        }
        ClassSchedule schedule = scheduleRepository.findById(booking.getClassScheduleId()).orElseThrow();
        if (startOf(schedule).isAfter(clock.now(booking.getPartnerId()))) {
            throw new BusinessException("TRIAL_NOT_STARTED", "The session has not started yet.");
        }
        booking.setStatus(status);
        bookingRepository.save(booking);
        if (status == TrialBookingStatus.NO_SHOW) {
            leadRepository.findById(booking.getLeadId()).ifPresent(lead -> {
                lead.setNextFollowUpAt(LocalDateTime.now());
                leadRepository.save(lead);
                funnel.note(lead, null, "The child did not come to the trial on " + schedule.getDate() + ". Call the parent to rebook.");
            });
        }
        return toDto(booking);
    }

    /** Nhận xét ngắn + đề xuất khoá của giáo viên. Chỉ sau khi đã điểm danh có mặt. */
    @Transactional
    public TrialBookingDto recordFeedback(Integer bookingId, String feedback, Integer recommendedCourseId, User user) {
        TrialBooking booking = loadForRecord(bookingId, user);
        if (booking.getStatus() != TrialBookingStatus.ATTENDED && booking.getStatus() != TrialBookingStatus.CONVERTED) {
            throw new BusinessException("TRIAL_NOT_ATTENDED", "Mark the child as attended before writing feedback.");
        }
        if (recommendedCourseId != null) {
            Course course = courseRepository.findById(recommendedCourseId)
                    .orElseThrow(() -> new BusinessException("COURSE_NOT_FOUND", "Course not found."));
            if (!booking.getRootTenantId().equals(rootOf(course.getPartnerId()))) {
                throw new BusinessException("COURSE_NOT_FOUND", "Course not found.");
            }
        }
        booking.setTeacherFeedback(feedback.strip());
        booking.setRecommendedCourseId(recommendedCourseId);
        booking.setFeedbackByUserId(user.getId());
        booking.setFeedbackAt(LocalDateTime.now());
        bookingRepository.save(booking);
        leadRepository.findById(booking.getLeadId()).ifPresent(lead ->
                funnel.note(lead, null, "Trial feedback from the teacher: " + feedback.strip()));
        return toDto(booking);
    }

    // ───────────────────────────── đọc ─────────────────────────────

    @Transactional(readOnly = true)
    public List<TrialBookingDto> forLead(Lead lead) {
        return bookingRepository.findByLeadIdOrderByIdDesc(lead.getId()).stream().map(this::toDto).toList();
    }

    /**
     * Danh sách học thử của cả trung tâm (hoặc một chi nhánh) trong khoảng ngày buổi học, cho màn quản trị.
     * Tối đa {@value #LIST_LIMIT} dòng, mới nhất trước. {@code status} null = mọi trạng thái.
     */
    @Transactional(readOnly = true)
    public List<TrialBookingDto> listForTenant(Integer rootTenantId, Integer branchId, LocalDate from, LocalDate to,
                                               TrialBookingStatus status) {
        LocalDate today = clock.today(rootTenantId);
        if (from == null) from = today.minusDays(30);
        if (to == null) to = today.plusDays(60);
        return bookingRepository.findForTenant(rootTenantId, branchId, from, to,
                        org.springframework.data.domain.PageRequest.of(0, LIST_LIMIT)).stream()
                .filter(b -> status == null || b.getStatus() == status)
                .map(this::toDto).toList();
    }

    /**
     * Lịch sử học thử của một học viên (qua lead đã chuyển). Học viên phải thuộc trung tâm của caller; nhân viên chi nhánh
     * chỉ thấy học viên của chi nhánh mình hoặc học viên cấp chuỗi (branchId null).
     */
    @Transactional(readOnly = true)
    public List<TrialBookingDto> forStudent(Integer studentId, Integer rootTenantId, Integer branchId) {
        var student = studentRepository.findByIdAndRootTenantId(studentId, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        if (branchId != null && student.getBranchId() != null && !branchId.equals(student.getBranchId())) {
            throw new ResourceNotFoundException("Student not found.");
        }
        return bookingRepository.findByStudentIdOrderByIdDesc(studentId).stream().map(this::toDto).toList();
    }

    /** Danh sách học thử của một buổi, cho giáo viên / học vụ. */
    @Transactional(readOnly = true)
    public List<TrialBookingDto> forSchedule(Integer scheduleId, User user) {
        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        ClassEntity clazz = classRepository.findById(schedule.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        access.assertCanView(user, rootOf(clazz.getPartnerId()), clazz.getPartnerId(), schedule.getTeacherId());
        return bookingRepository.findByClassScheduleIdOrderByIdAsc(scheduleId).stream()
                .filter(b -> b.getStatus() != TrialBookingStatus.CANCELLED)
                .map(this::toDto).toList();
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private TrialBooking loadForRecord(Integer bookingId, User user) {
        TrialBooking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Trial booking not found."));
        ClassSchedule schedule = scheduleRepository.findById(booking.getClassScheduleId()).orElse(null);
        access.assertCanRecord(user, booking.getRootTenantId(), booking.getPartnerId(), booking.getLeadId(),
                schedule == null ? null : schedule.getTeacherId());
        return booking;
    }

    /** Chỗ còn lại của buổi: sĩ số − chỗ đang bị chiếm của lớp − học thử đã đặt. null = lớp không giới hạn. */
    private Integer seatsLeft(ClassSchedule schedule, ClassEntity clazz) {
        if (clazz.getCapacity() == null || clazz.getCapacity() <= 0) return null;
        Integer rootId = rootOf(clazz.getPartnerId());
        Integer branchId = clazz.getPartnerId() == rootId ? null : clazz.getPartnerId();
        boolean effectiveCountsCapacity = academicPolicies.boolValue(rootId, branchId, clazz.getCourseId(),
                "admissions", "trialCountsCapacity", countsCapacity);
        return classOccupancy.sessionSeatsLeft(schedule, clazz, effectiveCountsCapacity);
    }

    private TrialSlot slotOf(ClassSchedule s, ClassEntity c, Integer left) {
        return new TrialSlot(s.getId(), c.getId(), c.getClassName(), c.getCourseId(), titleOf(c.getCourseId()),
                c.getPartnerId(), s.getDate(), s.getStartTime(), s.getEndTime(), left);
    }

    private TrialBookingDto toDto(TrialBooking b) {
        return toDto(b, leadRepository.findById(b.getLeadId()).orElse(null),
                scheduleRepository.findById(b.getClassScheduleId()).orElse(null),
                classRepository.findById(b.getClassId()).orElse(null));
    }

    private TrialBookingDto toDto(TrialBooking b, Lead lead, ClassSchedule schedule, ClassEntity clazz) {
        MoovPassKey pass = keyRepository.findByTrialBookingId(b.getId()).orElse(null);
        return new TrialBookingDto(b.getId(), b.getLeadId(), lead == null ? null : lead.getParentName(),
                lead == null ? null : lead.getChildName(), lead == null ? null : lead.getParentPhone(),
                b.getStudentId(), b.getClassId(), clazz == null ? null : clazz.getClassName(),
                b.getClassScheduleId(), schedule == null ? null : schedule.getDate(),
                schedule == null ? null : schedule.getStartTime(), schedule == null ? null : schedule.getEndTime(),
                b.getStatus(), b.getTeacherFeedback(), b.getRecommendedCourseId(), titleOf(b.getRecommendedCourseId()),
                pass == null ? null : pass.getKeyCode(), pass == null ? null : pass.getQrCodeData(),
                b.getFeedbackAt());
    }

    private void issueEntryPass(TrialBooking booking, Lead lead) {
        String keyCode;
        do {
            keyCode = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        } while (keyRepository.existsByKeyCode(keyCode));
        keyRepository.save(MoovPassKey.builder()
                .partnerId(booking.getPartnerId())
                .classId(booking.getClassId())
                .trialBookingId(booking.getId())
                .childName(lead.getChildName())
                .parentNameSnapshot(lead.getParentName())
                .source(MoovPassSource.TRIAL_BOOKING)
                .issuePrice(BigDecimal.ZERO)
                .passCategory(1).passType(1).durationDays(0)
                .totalSessions(1).remainingSessions(1)
                .keyCode(keyCode).qrCodeData(qrCodeService.generateQrCode(keyCode))
                .generatedAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7))
                .build());
    }

    private String titleOf(Integer courseId) {
        return courseId == null ? null : courseRepository.findById(courseId).map(Course::getTitle).orElse(null);
    }

    private Integer rootOf(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(Partner::resolveTenantRootId).orElse(partnerId);
    }

    private static LocalDateTime startOf(ClassSchedule schedule) {
        return LocalDateTime.of(schedule.getDate(), schedule.getStartTime() == null ? LocalTime.MIDNIGHT : schedule.getStartTime());
    }
}
