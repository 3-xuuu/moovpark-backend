package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AiParentContextResponse;
import com.moovpark.moovparkbackend.dto.response.AiEntitlementResponse;
import com.moovpark.moovparkbackend.dto.response.KidsmoovResponses;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.ScheduleService;
import com.moovpark.moovparkbackend.services.quota.AiCreditBalanceService;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Ngữ cảnh phụ huynh đã đăng nhập cho Moov AI (family-web widget).
 *
 * <p>WHY endpoint riêng dưới {@code /api/app} thay vì {@code /api/public/ai-context}:
 * dữ liệu con/lịch là PII của khách → KHÔNG được gate bằng service-key + customer_id
 * (client tự khai, giả mạo được). ai-service forward nguyên JWT của phụ huynh (header
 * {@code Authorization: Bearer}) → Spring Security xác thực như mọi request app,
 * {@link AppIdentityGuard#requireParent} chốt "chỉ xem của chính mình".</p>
 *
 * <p>Cửa sổ lịch cố định 7 ngày: đủ cho "hôm nay / tuần này", nhỏ để không phình prompt.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/app/ai-context")
@Tag(name = "AI Parent Context", description = "Logged-in parent context for Moov AI (family-web)")
public class AiParentContextController {

    private static final int WINDOW_DAYS = 7;
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final AppIdentityGuard identityGuard;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final PartnerRepository partnerRepository;
    private final ScheduleService scheduleService;
    private final AiCreditBalanceService aiCreditBalanceService;
    private final com.moovpark.moovparkbackend.services.ParentConsentService parentConsentService;

    @Operation(summary = "[APP] Moov AI availability for the authenticated parent's center")
    @GetMapping("/entitlement")
    @PreAuthorize("hasRole('PARENT')")
    @Transactional(readOnly = true)
    public ResponseEntity<AiEntitlementResponse> entitlement(@AuthenticationPrincipal User user) {
        Parent parent = identityGuard.requireParent(user, null);
        var node = partnerRepository.findById(parent.getPartnerId()).orElse(null);
        if (node == null) {
            return ResponseEntity.ok(new AiEntitlementResponse(false, false, 0, false, false));
        }
        Integer rootId = node.getParentId() != null ? node.getParentId() : node.getId();
        var balance = aiCreditBalanceService.forRoot(rootId);

        // Consumption temporarily unavailable must not hide a paid feature. The
        // runtime gate in ai-service remains authoritative while `stale=true`.
        boolean available = balance.aiEnabled()
                && (balance.stale() || balance.unlimited() || (balance.remaining() != null && balance.remaining() > 0));
        return ResponseEntity.ok(new AiEntitlementResponse(
                balance.aiEnabled(), available, balance.remaining(), balance.unlimited(), balance.stale()));
    }

    @Operation(summary = "[APP] Children + next-7-day sessions of the authenticated parent, for Moov AI")
    @GetMapping("/me")
    @PreAuthorize("hasRole('PARENT')")
    @Transactional(readOnly = true)
    public ResponseEntity<AiParentContextResponse> me(@AuthenticationPrincipal User user) {
        Parent parent = identityGuard.requireParent(user, null);
        int partnerId = parent.getPartnerId();

        ZoneId zone = partnerRepository.findById(partnerId)
                .map(p -> TimeZoneResolver.fromCountry(p.getCountry()))
                .orElse(TimeZoneResolver.DEFAULT_ZONE);
        LocalDate today = LocalDate.now(zone);

        // Tên, lớp và lịch của trẻ chỉ được đưa vào AI khi phụ huynh đã đồng ý AI_PROCESSING (cùng quy tắc với
        // nháp báo cáo AI: AI_CONSENT_MISSING). Chưa đồng ý → không truy vấn dữ liệu trẻ, trả danh sách rỗng.
        boolean consent = parentConsentService.hasGranted(parent.getId(),
                com.moovpark.moovparkbackend.models.enums.ConsentPurpose.AI_PROCESSING);
        if (!consent) {
            return ResponseEntity.ok(new AiParentContextResponse(parent.getId(), parent.getFullName(),
                    parent.getPhone(), partnerId, today.toString(), List.of(), List.of(), false));
        }

        List<Student> students = studentRepository.findByParentId(parent.getId());
        List<AiParentContextResponse.Child> children = students.stream()
                .map(s -> new AiParentContextResponse.Child(
                        s.getId(),
                        s.getFullName(),
                        s.getDateOfBirth() != null ? Period.between(s.getDateOfBirth(), today).getYears() : null,
                        s.getStatus(),
                        studentClassRepository.findByStudentId(s.getId()).stream()
                                .filter(sc -> !sc.isWithdrawn() && sc.getClassEntity() != null)
                                .map(sc -> sc.getClassEntity().getClassName())
                                .filter(Objects::nonNull)
                                .distinct()
                                .toList()))
                .toList();

        // studentList của lịch gồm cả bé được giám hộ (TC-C-07); ngữ cảnh AI chỉ gửi con của chính PH này,
        // vì đồng ý AI_PROCESSING ở trên là của PH này, không thay cho phụ huynh chính của bé khác.
        var ownIds = students.stream().map(Student::getId).collect(java.util.stream.Collectors.toSet());
        List<AiParentContextResponse.Session> sessions = scheduleService
                .getSchedulesByParentAndDateRange(parent.getId(), partnerId, today, today.plusDays(WINDOW_DAYS))
                .stream()
                .sorted(Comparator.comparing(KidsmoovResponses.ScheduleDto::date, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(KidsmoovResponses.ScheduleDto::startTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(s -> new AiParentContextResponse.Session(
                        s.date() != null ? s.date().toString() : null,
                        s.startTime() != null ? s.startTime().format(HHMM) : null,
                        s.endTime() != null ? s.endTime().format(HHMM) : null,
                        s.className(),
                        s.teacherName(),
                        s.status(),
                        s.studentList() != null
                                ? s.studentList().stream().map(KidsmoovResponses.StudentDto::id).filter(ownIds::contains).toList()
                                : List.of()))
                .toList();

        return ResponseEntity.ok(new AiParentContextResponse(
                parent.getId(), parent.getFullName(), parent.getPhone(), partnerId, today.toString(), children, sessions, true));
    }
}
