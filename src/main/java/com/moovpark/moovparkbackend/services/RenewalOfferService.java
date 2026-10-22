package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.RenewalOfferRequests.AcceptRequest;
import com.moovpark.moovparkbackend.dto.request.RenewalOfferRequests.OfferRequest;
import com.moovpark.moovparkbackend.dto.response.RenewalOfferResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Tái tục (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6): trung tâm đề nghị học viên học tiếp ở một lớp; đề nghị giữ một chỗ của lớp
 * đích tới hết {@code renewal.priorityHoldDays} ngày (mặc định 14) để người đăng ký chung không chiếm mất. Phụ huynh nhận thì
 * tạo đơn đăng ký thường (kèm điều khoản theo phiên bản) và duyệt luôn; từ chối hoặc quá hạn thì nhả chỗ cho hàng chờ.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RenewalOfferService {

    static final int DEFAULT_PRIORITY_HOLD_DAYS = 14;
    /** Nhận đề nghị chậm nhất ngần ấy ngày trước ngày bế giảng lớp cũ thì được ưu đãi đăng ký sớm. */
    static final int DEFAULT_EARLY_BIRD_DAYS_BEFORE_END = 7;

    /** Ưu đãi đăng ký sớm theo chính sách: giảm {@code percent}% nếu nhận đề nghị tới hết ngày {@code until}. */
    public record EarlyBird(int percent, LocalDate until) {}

    private final RenewalOfferRepository offerRepository;
    private final ClassRepository classRepository;
    private final CourseRepository courseRepository;
    private final PartnerRepository partnerRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final ParentRepository parentRepository;
    private final AcademicPolicyService academicPolicies;
    private final SeatWaitlistService seatWaitlistService;
    private final RegistrationService registrationService;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    // ───────────────────────── nhân viên ─────────────────────────

    /** Tạo đề nghị cho nhiều học viên. Mỗi dòng độc lập: dòng lỗi vào {@code failures}, không chặn dòng khác. */
    @Transactional
    public CreateResult create(List<OfferRequest> requests, Integer rootId, Integer branchId, Integer actorUserId) {
        List<OfferDto> created = new ArrayList<>();
        List<OfferFailure> failures = new ArrayList<>();
        for (OfferRequest request : requests) {
            try {
                created.add(toDto(createOne(request, rootId, branchId, actorUserId)));
            } catch (BusinessException | ResourceNotFoundException ex) {
                failures.add(new OfferFailure(request.studentId(), request.toClassId(), ex.getMessage()));
            }
        }
        return new CreateResult(created, failures);
    }

    private RenewalOffer createOne(OfferRequest request, Integer rootId, Integer branchId, Integer actorUserId) {
        ClassEntity from = classInScope(request.fromClassId(), rootId, branchId);
        // Lớp đích có thể ở chi nhánh khác của cùng trung tâm; chỉ cần cùng root.
        ClassEntity to = classInScope(request.toClassId(), rootId, null);
        if (from.getId().equals(to.getId())) {
            throw new BusinessException("RENEWAL_SAME_CLASS", "The next class must be different from the current class.");
        }
        StudentClass enrollment = studentClassRepository.findByStudentIdAndClassId(request.studentId(), from.getId()).orElse(null);
        if (enrollment == null || enrollment.getStatus() != EnrollmentStatus.ACTIVE) {
            throw new BusinessException("STUDENT_NOT_IN_CLASS", "The student is not an active student of the current class.");
        }
        if (!to.isAcceptingEnrollments()) {
            throw new BusinessException("CLASS_CLOSED", "The next class is closed.");
        }
        StudentClass already = studentClassRepository.findByStudentIdAndClassId(request.studentId(), to.getId()).orElse(null);
        if (already != null && already.getStatus() == EnrollmentStatus.ACTIVE) {
            throw new BusinessException("ALREADY_ENROLLED", "The student already studies in the next class.");
        }
        if (offerRepository.findFirstByStudentIdAndToClassIdAndStatus(request.studentId(), to.getId(), RenewalOfferStatus.OFFERED).isPresent()) {
            throw new BusinessException("OFFER_EXISTS", "There is already an open offer for this student and class.");
        }
        // Khoá dòng lớp rồi đếm chỗ, cùng cách duyệt đơn: hai đề nghị không cùng giữ chỗ cuối.
        ClassEntity locked = classRepository.findByIdForUpdate(to.getId()).orElseThrow();
        if (seatWaitlistService.isFull(locked)) {
            throw new BusinessException("CLASS_FULL", "The next class has no free seat to hold.");
        }
        int holdDays = academicPolicies.intValue(rootId, branchOf(to, rootId), to.getCourseId(),
                "renewal", "priorityHoldDays", DEFAULT_PRIORITY_HOLD_DAYS);
        RenewalOffer offer = offerRepository.save(RenewalOffer.builder()
                .rootTenantId(rootId).studentId(request.studentId()).fromClassId(from.getId()).toClassId(to.getId())
                .createdByUserId(actorUserId).priorityHoldUntil(LocalDateTime.now().plusDays(Math.max(1, holdDays)))
                .note(request.note()).build());
        notifyParent(offer, to, false);
        return offer;
    }

    @Transactional(readOnly = true)
    public List<OfferDto> list(Integer rootId, Integer branchId, Integer fromClassId) {
        List<RenewalOffer> offers;
        if (fromClassId != null) {
            classInScope(fromClassId, rootId, branchId);
            offers = offerRepository.findByFromClassIdOrderByOfferedAtDesc(fromClassId);
        } else {
            offers = offerRepository.findByRootTenantIdOrderByOfferedAtDesc(rootId);
            if (branchId != null) {
                offers = offers.stream().filter(o -> classRepository.findById(o.getFromClassId())
                        .map(c -> branchId.equals(c.getPartnerId())).orElse(false)).toList();
            }
        }
        return offers.stream().map(this::toDto).toList();
    }

    @Transactional
    public OfferDto withdraw(Integer offerId, Integer rootId, Integer branchId) {
        RenewalOffer offer = ownedOffer(offerId, rootId, branchId);
        if (offer.getStatus() != RenewalOfferStatus.OFFERED) {
            throw new BusinessException("OFFER_NOT_OPEN", "Only an open offer can be withdrawn.");
        }
        close(offer, RenewalOfferStatus.WITHDRAWN, null);
        return toDto(offer);
    }

    /** Đề nghị gần nhất của một học viên từ một lớp cũ (mọi trạng thái); null nếu chưa có. */
    @Transactional(readOnly = true)
    public RenewalOffer latestFor(Integer studentId, Integer fromClassId) {
        return offerRepository.findByFromClassIdOrderByOfferedAtDesc(fromClassId).stream()
                .filter(o -> o.getStudentId().equals(studentId)).findFirst().orElse(null);
    }

    // ───────────────────────── phụ huynh ─────────────────────────

    @Transactional(readOnly = true)
    public List<OfferDto> openForParent(Integer parentId) {
        List<Integer> children = studentRepository.findByParentId(parentId).stream().map(Student::getId).toList();
        if (children.isEmpty()) return List.of();
        LocalDateTime now = LocalDateTime.now();
        return offerRepository.findByStudentIdInAndStatusOrderByOfferedAtDesc(children, RenewalOfferStatus.OFFERED).stream()
                .filter(o -> o.isLive(now)).map(this::toDto).toList();
    }

    /**
     * Nhận đề nghị: đánh dấu ACCEPTED TRƯỚC khi tạo đơn để chính chỗ đang giữ không bị đếm hai lần lúc duyệt, rồi tạo đơn qua
     * đường đăng ký thường (bắt buộc đồng ý đúng phiên bản điều khoản) và duyệt luôn. Lỗi ở bước nào thì cả giao dịch rollback,
     * đề nghị vẫn OFFERED.
     */
    @Transactional
    public OfferDto accept(Integer offerId, Integer parentId, AcceptRequest request) {
        RenewalOffer offer = parentOffer(offerId, parentId);
        if (!offer.isLive(LocalDateTime.now())) {
            throw new BusinessException("OFFER_EXPIRED", "This offer is no longer open.");
        }
        ClassEntity to = classRepository.findById(offer.getToClassId()).orElseThrow();
        // Chụp ưu đãi đăng ký sớm NGAY lúc nhận: chính sách đổi sau đó, hay hạn trôi qua trong lúc staff sinh phiếu thu,
        // không được đổi cái phụ huynh đã thấy trên thẻ đề nghị.
        classRepository.findById(offer.getFromClassId())
                .flatMap(from -> earlyBirdFor(from, to, offer.getRootTenantId()))
                .filter(eb -> !LocalDate.now().isAfter(eb.until()))
                .ifPresent(eb -> offer.setEarlyBirdPercent(eb.percent()));
        offer.setStatus(RenewalOfferStatus.ACCEPTED);
        offer.setRespondedAt(LocalDateTime.now());
        offerRepository.saveAndFlush(offer);

        var registration = registrationService.registerClassAccepted(offer.getStudentId(), offer.getToClassId(), parentId,
                Boolean.TRUE.equals(request.termsAccepted()), request.termsVersion());
        registrationService.approve(registration.getId(), to.getPartnerId());
        offer.setRegistrationRequestId(registration.getId());
        offerRepository.save(offer);
        return toDto(offer);
    }

    @Transactional
    public OfferDto decline(Integer offerId, Integer parentId, String reason) {
        RenewalOffer offer = parentOffer(offerId, parentId);
        if (offer.getStatus() != RenewalOfferStatus.OFFERED) {
            throw new BusinessException("OFFER_NOT_OPEN", "This offer is no longer open.");
        }
        close(offer, RenewalOfferStatus.DECLINED, reason);
        return toDto(offer);
    }

    // ───────────────────────── job ─────────────────────────

    /** Đề nghị quá hạn giữ chỗ → EXPIRED, nhả chỗ cho hàng chờ, báo phụ huynh. @return số đề nghị đã hết hạn */
    @Transactional
    public int expireDue(LocalDateTime now) {
        int expired = 0;
        for (RenewalOffer offer : offerRepository.findByStatusAndPriorityHoldUntilBefore(RenewalOfferStatus.OFFERED, now)) {
            close(offer, RenewalOfferStatus.EXPIRED, null);
            classRepository.findById(offer.getToClassId()).ifPresent(to -> notifyParent(offer, to, true));
            expired++;
        }
        return expired;
    }

    // ───────────────────────── nội bộ ─────────────────────────

    /**
     * Ưu đãi đăng ký sớm của chính sách (gốc → chi nhánh → khoá của lớp đích): {@code renewal.earlyBirdPercent} (0 = tắt) và
     * {@code renewal.earlyBirdDaysBeforeEnd}. Hạn tính từ ngày bế giảng của LỚP CŨ; lớp cũ không có ngày bế giảng (lớp liên tục)
     * thì không có ưu đãi vì không có mốc để so.
     */
    public Optional<EarlyBird> earlyBirdFor(ClassEntity from, ClassEntity to, Integer rootId) {
        if (from == null || to == null || from.getEndDate() == null) return Optional.empty();
        Integer branch = branchOf(to, rootId);
        int percent = academicPolicies.intValue(rootId, branch, to.getCourseId(), "renewal", "earlyBirdPercent", 0);
        if (percent <= 0 || percent > 100) return Optional.empty();
        int days = academicPolicies.intValue(rootId, branch, to.getCourseId(), "renewal", "earlyBirdDaysBeforeEnd",
                DEFAULT_EARLY_BIRD_DAYS_BEFORE_END);
        return Optional.of(new EarlyBird(percent, from.getEndDate().minusDays(Math.max(0, days))));
    }

    /** Đóng đề nghị và nhả chỗ: mời người đầu hàng chờ nếu lớp đích có chỗ trống. */
    private void close(RenewalOffer offer, RenewalOfferStatus status, String declineReason) {
        offer.setStatus(status);
        offer.setRespondedAt(LocalDateTime.now());
        offer.setDeclineReason(declineReason);
        offerRepository.saveAndFlush(offer);
        try {
            seatWaitlistService.offerFreeSeats(offer.getToClassId());
        } catch (Exception ex) {
            log.warn("Could not offer the freed seat of class {}: {}", offer.getToClassId(), ex.getMessage());
        }
    }

    private void notifyParent(RenewalOffer offer, ClassEntity to, boolean expired) {
        try {
            Student student = studentRepository.findById(offer.getStudentId()).orElse(null);
            if (student == null || student.getParentId() == null) return;
            var parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;
            String lang = tenantLanguageService.uiLangFor(offer.getRootTenantId());
            String className = to.getClassName() == null ? "" : to.getClassName();
            String body = expired
                    ? ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.RENEWAL_OFFER_EXPIRED_BODY, className)
                    : ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.RENEWAL_OFFER_BODY, className,
                            offer.getPriorityHoldUntil().toLocalDate());
            notificationService.notifyParentUser(offer.getRootTenantId(), parent.getUserId(),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.RENEWAL_OFFER_TITLE), body, null);
        } catch (Exception ex) {
            log.warn("Renewal offer notification failed (offer {}): {}", offer.getId(), ex.getMessage());
        }
    }

    private OfferDto toDto(RenewalOffer o) {
        Student student = studentRepository.findById(o.getStudentId()).orElse(null);
        ClassEntity from = classRepository.findById(o.getFromClassId()).orElse(null);
        ClassEntity to = classRepository.findById(o.getToClassId()).orElse(null);
        String courseTitle = to == null || to.getCourseId() == null ? null
                : courseRepository.findById(to.getCourseId()).map(c -> c.getTitle()).orElse(null);
        // Đề nghị còn mở: ưu đãi tính theo chính sách hiện hành (còn hạn mới hiện); đã nhận: số đã chụp lúc nhận.
        Integer earlyPercent = o.getEarlyBirdPercent();
        LocalDate earlyUntil = null;
        if (o.getStatus() == RenewalOfferStatus.OFFERED) {
            EarlyBird live = earlyBirdFor(from, to, o.getRootTenantId())
                    .filter(eb -> !LocalDate.now().isAfter(eb.until())).orElse(null);
            earlyPercent = live == null ? null : live.percent();
            earlyUntil = live == null ? null : live.until();
        }
        return new OfferDto(o.getId(), o.getStudentId(), student == null ? null : student.getFullName(),
                o.getFromClassId(), from == null ? null : from.getClassName(),
                o.getToClassId(), to == null ? null : to.getClassName(), courseTitle,
                o.getStatus(), o.getOfferedAt(), o.getPriorityHoldUntil(), o.getRespondedAt(),
                o.getRegistrationRequestId(), o.getNote(), earlyPercent, earlyUntil);
    }

    private RenewalOffer ownedOffer(Integer offerId, Integer rootId, Integer branchId) {
        RenewalOffer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + offerId));
        if (!rootId.equals(offer.getRootTenantId())) throw new ResourceNotFoundException("Offer not found: " + offerId);
        if (branchId != null) classInScope(offer.getFromClassId(), rootId, branchId);
        return offer;
    }

    private RenewalOffer parentOffer(Integer offerId, Integer parentId) {
        RenewalOffer offer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + offerId));
        Student student = studentRepository.findById(offer.getStudentId()).orElse(null);
        if (student == null || !parentId.equals(student.getParentId())) {
            throw new ResourceNotFoundException("Offer not found: " + offerId);
        }
        return offer;
    }

    private ClassEntity classInScope(Integer classId, Integer rootId, Integer branchId) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootId.equals(root) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        return clazz;
    }

    private static Integer branchOf(ClassEntity clazz, Integer rootId) {
        return rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
    }
}
