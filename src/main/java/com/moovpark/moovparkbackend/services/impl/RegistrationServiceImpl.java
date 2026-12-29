package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.dto.request.CreatePaymentIntentRequest;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentForParentResponse;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.RegistrationResponse;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.RegistrationTerms;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.AcademicPolicyService;
import com.moovpark.moovparkbackend.services.EnrollmentService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.OperatingUnitService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.GuardianAccessService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RegistrationPaymentCleanup;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RegistrationService — nghiệp vụ đăng ký học + ConfirmInvoice workflow.
 * <p>
 * State machine: PENDING → PAID (approve) → CONFIRMED (confirmInvoice)
 *                PENDING → CANCELLED (reject)
 * <p>
 * State transitions live in {@link RegistrationRequest} entity (Rich Domain).
 * Service orchestrates the workflow: validate → transition → persist side-effects.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RegistrationServiceImpl implements RegistrationService, TuitionPaymentApplier {

    private final RegistrationRequestRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final ClassRepository classRepository;
    private final ParentRepository parentRepository;
    private final StudentClassRepository studentClassRepository;
    private final InvoiceRepository invoiceRepository;
    private final PartnerRepository partnerRepository;
    private final AttendanceRepository attendanceRepository;
    private final FileService fileService;
    private final MoovPassKeyService moovPassKeyService;
    private final RevenueLedgerService revenueLedgerService;
    private final TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository tuitionChargeAllocations;
    private final TuitionPaymentGatewayResolver tuitionGatewayResolver;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final BankAccountService bankAccountService;
    private final CallerContextService callerContextService;
    private final FinanceSettingsService financeSettingsService;
    private final PlanQuotaValidator quotaValidator;
    private final RegistrationPaymentCleanup paymentCleanup;
    private final EnrollmentService enrollmentService;
    private final LeadRepository leadRepository;
    private final com.moovpark.moovparkbackend.services.LeadFunnelService leadFunnelService;
    private final com.moovpark.moovparkbackend.services.SeatWaitlistService seatWaitlistService;
    private final AcademicPolicyService academicPolicyService;
    private final com.moovpark.moovparkbackend.repositories.RenewalOfferRepository renewalOfferRepository;
    private final com.moovpark.moovparkbackend.services.WinbackService winbackService;
    private final com.moovpark.moovparkbackend.services.ClassOccupancyService classOccupancy;

    /** Đơn đã duyệt giữ chỗ bao lâu để chờ tiền (giờ). Mặc định 72; chính sách học vụ theo trung tâm thay thế ở H3. */
    @Value("${app.registration.seat-hold-hours:72}")
    private int seatHoldHours;

    /** Đã có link thanh toán mới tạo trong khoảng này thì chưa nhả chỗ: phụ huynh có thể đang ở cổng thanh toán. */
    @Value("${app.registration.seat-hold-payment-grace-minutes:60}")
    private int seatHoldPaymentGraceMinutes;

    /** Người giám hộ phụ (A9-02); null trong unit test dựng tay. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private GuardianAccessService guardians;

    @Value("${app.payos-tuition.return-url}")
    private String payOsReturnUrl;

    @Value("${app.payos-tuition.cancel-url}")
    private String payOsCancelUrl;

    /**
     * Bằng chứng thanh toán — 2 nhánh loại trừ nhau (xem Invoice.paymentProvider
     * javadoc): tay = ảnh chứng từ + STK snapshot; cổng = provider + mã giao dịch.
     */
    private record PaymentEvidence(String proofUrl, BankAccount bankSnapshot,
                                    String paymentProvider, String paymentReference,
                                    InvoicePaymentMethod method, PaymentSenderInfo sender,
                                    Integer confirmedBy, Integer custodianNodeId, Integer creditChargeId,
                                    BigDecimal creditAmount, String creditPaymentHash) {
        PaymentEvidence(String proofUrl, BankAccount bankSnapshot, String paymentProvider, String paymentReference,
                        InvoicePaymentMethod method, PaymentSenderInfo sender, Integer confirmedBy,
                        Integer custodianNodeId, Integer creditChargeId) {
            this(proofUrl,bankSnapshot,paymentProvider,paymentReference,method,sender,confirmedBy,custodianNodeId,
                    creditChargeId,null,null);
        }
        /**
         * Tay = staff hoặc PH khai (đợt A): method BANK_TRANSFER/CASH, người gửi, người
         * xác nhận. CASH không có STK nhận → bankSnapshot null là hợp lệ.
         */
        static PaymentEvidence manual(InvoicePaymentMethod method, String proofUrl, BankAccount bankSnapshot,
                                      PaymentSenderInfo sender, Integer confirmedBy, Integer custodianNodeId) {
            return new PaymentEvidence(proofUrl, bankSnapshot, null, null, method, sender, confirmedBy,
                    custodianNodeId, null);
        }

        /**
         * Cổng: method suy từ tên vendor; không có người gửi/người xác nhận (webhook).
         * Người giữ tiền = merchant đã tạo link ({@code intent.gatewayPartnerId}, L5).
         */
        static PaymentEvidence online(String provider, String transactionId, Integer custodianNodeId) {
            return new PaymentEvidence(null, null, provider, transactionId,
                    InvoicePaymentMethod.fromProvider(provider), null, null, custodianNodeId, null);
        }
    }

    private int seatHoldHoursFor(RegistrationRequest request) {
        ClassEntity clazz = classRepository.findById(request.getClassId()).orElse(null);
        Integer nodeId = clazz != null ? clazz.getPartnerId() : request.getPartnerId();
        Integer rootId = partnerRepository.findById(nodeId).map(Partner::resolveTenantRootId).orElse(nodeId);
        Integer branchId = nodeId != null && !nodeId.equals(rootId) ? nodeId : null;
        Integer courseId = clazz == null ? null : clazz.getCourseId();
        return academicPolicyService.intValue(rootId, branchId, courseId,
                "registration", "seatHoldHours", seatHoldHours);
    }

    /**
     * Nội dung hoá đơn dùng chung cho cả 2 luồng xác nhận (tay/cổng) — tách
     * khỏi ConfirmInvoiceRequest vì luồng cổng đọc từ TuitionPaymentIntent
     * (snapshot lúc tạo link), không có request gốc nữa khi webhook tới.
     */
    private record InvoiceContent(BigDecimal amount, String note, Integer sessions,
                                   Boolean invoiceRequested, String companyName, String taxCode,
                                   String invoiceAddress, String invoiceEmail, String currencyCode) {}

    // ══════════════════════════════════════════════════════════
    //                         CRUD
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public RegistrationResponse.RegisterFormPage listRegisterForm(Integer partnerId) {
        var rawRequests = new java.util.LinkedHashSet<>(registrationRepository.findWithDetailsByPartnerId(partnerId))
                .stream().toList();
        var chargedIds = chargedRegistrationIds(rawRequests.stream().map(RegistrationRequest::getId).toList());
        var requests = rawRequests.stream()
                .map(r -> toSummary(r, chargedIds.contains(r.getId())))
                .toList();

        // WHY resolve scope?
        //   -> Caller co the la PARTNER (zone) hoac CENTER/COMPLEX (root).
        //      Student pool neo o root, nhung scope dropdown KHAC nhau theo caller:
        //        - ZONE (co parent): privacy-first — chi HS "nha" (branch_id=zone)
        //          + HS cap chuoi (branch_id IS NULL). KHONG lo HS rieng cua zone
        //          anh em. Hoc cheo = root de HS o cap chuoi. Khop P5 isolation.
        //        - ROOT (Complex/Center): toan pool theo rootTenantId.
        var partner = partnerRepository.findById(partnerId).orElse(null);
        boolean isZone = partner != null && partner.getParentId() != null;
        Integer rootTenantId = isZone ? partner.getParentId() : partnerId;

        var studentPool = isZone
                ? studentRepository.findRegistrableInZone(rootTenantId, partnerId)
                : studentRepository.findByRootTenantId(rootTenantId);
        var students = studentPool.stream()
                .map(s -> new RegistrationResponse.StudentDropdown(
                        s.getId(), s.getFullName(), s.getDateOfBirth()))
                .toList();

        // Class scope giu nguyen theo partnerId (= zoneId neu PARTNER caller,
        // = root if root caller). ClassRepository.findByPartnerId co built-in
        // logic (partner.parentId chain) nen ca 2 truong hop chay dung.
        // Ẩn lớp đã đóng khỏi dropdown đăng ký — lớp hết kỳ không nhận HS mới.
        var classes = classRepository.findByPartnerId(partnerId)
                .stream()
                .filter(c -> c.isAcceptingEnrollments())
                .map(c -> new RegistrationResponse.ClassDropdown(c.getId(), c.getClassName())).toList();

        // Bank accounts (P6): zone đã được uỷ quyền + khai báo STK active riêng →
        // hiện STK của ZONE (tự thu); chưa có → fallback STK trung tâm (root).
        var bankList = loadBankList(bankAccountService.resolvePaymentBankOwnerId(partnerId));

        return new RegistrationResponse.RegisterFormPage(requests, students, classes, bankList);
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationResponse.RegistrationSummary getRequest(Integer requestId, Integer partnerId) {
        var r = findOwnedRequest(requestId, partnerId);
        boolean hasCharge = tuitionChargeRepository
                .existsByRegistrationRequestIdAndStatusNot(r.getId(), TuitionChargeStatus.CANCELLED);
        return toSummary(r, hasCharge);
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationResponse.RegistrationDetail getRegistrationDetail(Integer requestId, Integer partnerId) {
        var r = findOwnedRequest(requestId, partnerId);
        // 1 đơn thường có 1 Invoice; nếu nhiều (re-confirm) lấy bản mới nhất theo
        //   confirmedAt → createdAt. PENDING/PAID chưa confirm → invoice = null.
        var invoice = invoiceRepository.findByRegistrationRequestId(requestId).stream()
                .max(java.util.Comparator.comparing(
                        (Invoice i) -> i.getConfirmedAt() != null ? i.getConfirmedAt() : i.getCreatedAt(),
                        java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())))
                .orElse(null);
        return toDetail(r, invoice);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RegistrationResponse.RegistrationSummary> pageRequests(
            Integer partnerId, String search, Pageable pageable) {
        // 2-query pattern — tranh in-memory pagination khi co JOIN FETCH.
        String searchTerm = search == null ? "" : search.trim();
        Page<Integer> idPage = registrationRepository.pageRequestIds(partnerId, searchTerm, pageable);
        if (idPage.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, idPage.getTotalElements());
        }
        List<RegistrationRequest> requests =
                registrationRepository.findWithDetailsByIdIn(idPage.getContent());
        Map<Integer, RegistrationRequest> byId = requests.stream()
                .collect(Collectors.toMap(RegistrationRequest::getId, Function.identity()));
        var chargedIds = chargedRegistrationIds(idPage.getContent());
        List<RegistrationResponse.RegistrationSummary> ordered = idPage.getContent().stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .map(r -> toSummary(r, chargedIds.contains(r.getId())))
                .toList();
        return new PageImpl<>(ordered, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional
    public void saveRequest(com.moovpark.moovparkbackend.dto.request.RegistrationRequest req, Integer partnerId) {
        // Guard: lớp, học viên, phụ huynh đều phải thuộc phạm vi người gọi. Ngoài phạm vi trả 404 như không tồn tại.
        var clazz = classRepository.findById(req.classId())
                .filter(c -> isOwnNodeOrBranch(c.getPartnerId(), partnerId))
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        // Guard: lớp đã đóng → không nhận đăng ký mới (hết kỳ, mở lớp khác).
        if (!clazz.isAcceptingEnrollments()) {
            throw new BusinessException("This class is closed and no longer accepts new registrations.");
        }

        // Guard: cùng pool học viên với dropdown ở listRegisterForm (chi nhánh: học viên nhà + cấp chuỗi).
        // Học viên không tồn tại cũng rơi vào đây, tránh FK vi phạm lúc lưu (TC-J-200).
        Integer rootTenantId = resolveRootTenantId(partnerId);
        boolean zone = !rootTenantId.equals(partnerId);
        var student = studentRepository.findById(req.studentId())
                .filter(s -> rootTenantId.equals(s.getRootTenantId()))
                .filter(s -> !zone || s.getBranchId() == null || partnerId.equals(s.getBranchId()))
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        if (req.parentId() != null && !isParentOf(req.parentId(), student)) {
            throw new ResourceNotFoundException("Parent not found.");
        }

        // Guard: duplicate check — đơn đã bị từ chối / huỷ không chặn đăng ký lại cùng lớp.
        if (registrationRepository.existsByStudentIdAndClassIdAndStatusNotIn(
                req.studentId(), req.classId(), RegistrationStatus.WITHOUT_SEAT)) {
            throw new BusinessException("Student already registered for this class.");
        }

        // Lớp đầy → vào hàng chờ; còn chỗ → chờ duyệt. Trạng thái không nhận từ client (ROLE-AUDIT H1a).
        boolean waitlisted = seatWaitlistService.isFull(clazz);
        var request = RegistrationRequest.builder()
                .studentId(req.studentId())
                .classId(req.classId())
                .parentId(req.parentId())
                // Đơn thuộc đơn vị của lớp (như đơn từ app / lead), không phải của người bấm tạo.
                .partnerId(clazz.getPartnerId())
                .status(waitlisted ? RegistrationStatus.WAITLISTED : RegistrationStatus.PENDING)
                .note(req.note())
                .requestedAt(LocalDateTime.now())
                .build();

        snapshotAcademicTerms(request, clazz);

        registrationRepository.save(request);
        if (waitlisted) seatWaitlistService.notifyWaitlisted(request, clazz);
        log.info("Registration saved: student={}, class={}", req.studentId(), req.classId());
    }

    /**
     * ROLE-AUDIT Đợt F1 (23/09/2026): trước đây hard-delete BẤT KỲ status nào —
     * xoá xong 1 đơn PAID/CONFIRMED là mất dấu tiền đã thu / đã vào lớp vĩnh
     * viễn, không audit trail nào giữ lại (FE chỉ ẩn nút Xoá cho PENDING/
     * CANCELLED, KHÔNG phải backend enforce — gọi thẳng API vẫn xoá được).
     *
     * <p>CONFIRMED đã có lối thoát đúng: {@code PATCH /{id}/cancel}
     * ({@link #cancelConfirmed}) — huỷ có kiểm soát (revoke pass, mark
     * withdrawn, ghi reversal ledger). PAID hiện CHƯA có transition huỷ nào
     * (chỉ {@code approve}: PENDING→PAID và {@code confirmInvoice}:
     * PAID→CONFIRMED) — đây là khoảng trống nghiệp vụ có sẵn từ trước, KHÔNG
     * tự thêm transition mới ở đây (chạm ledger/revenue, cần quyết định riêng
     * của Partner) — chỉ chặn xoá, báo rõ trong message.</p>
     */
    @Override
    @Transactional
    public void deleteRequest(Integer requestId, Integer partnerId) {
        var request = findOwnedRequest(requestId, partnerId);
        if (request.getStatus() == RegistrationStatus.CONFIRMED) {
            throw new ForbiddenException(
                    "CONFIRMED orders cannot be deleted directly — use PATCH /{id}/cancel for a controlled cancellation.");
        }
        if (request.getStatus() == RegistrationStatus.PAID) {
            throw new ForbiddenException(
                    "PAID orders (payment collected) cannot be deleted directly. There is no dedicated cancel API for " +
                            "PAID status yet — contact the technical team if this order needs to be cancelled.");
        }
        registrationRepository.delete(request);
    }

    // ══════════════════════════════════════════════════════════
    //                       WORKFLOW
    // ══════════════════════════════════════════════════════════

    /**
     * Parent đăng ký lớp học cho học sinh.
     * Business rules:
     *  1. Chưa có đơn còn hiệu lực cho lớp này (đơn đã từ chối / huỷ không tính)
     *  2. Lớp phải tồn tại, còn mở, cùng tenant với học viên
     *
     * <p>Không còn đòi học viên "Currently studying": học viên đã học xong ("Finish"), đã nghỉ hoặc đang bảo lưu
     * muốn học tiếp vẫn đăng ký lại được. Trạng thái được đặt lại khi thu đủ tiền (xem
     * {@code enrollStudentInClass}); quota gói cước kiểm lúc duyệt đơn, trước khi nhận tiền.</p>
     */
    @Override
    @Transactional
    public RegistrationRequest registerClass(Integer studentId, Integer classId, Integer parentId) {
        var student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));

        if (student.getParentId() == null || !student.getParentId().equals(parentId)) {
            throw new ForbiddenException("Parents may only register their own children.");
        }

        var classEntity = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer classRootId = partnerRepository.findById(classEntity.getPartnerId())
                .map(Partner::resolveTenantRootId)
                .orElseThrow(() -> new ResourceNotFoundException("Class tenant not found."));
        if (student.getRootTenantId() == null || !student.getRootTenantId().equals(classRootId)) {
            throw new ForbiddenException("Student and class must belong to the same tenant.");
        }

        if (!classEntity.isAcceptingEnrollments()) {
            throw new BusinessException("This class is closed and no longer accepts new registrations.");
        }
        // TC-C-08: lớp đã qua ngày kết thúc bị ẩn khỏi danh sách; gửi thẳng classId cũng không được nhận.
        if (classEntity.getEndDate() != null && classEntity.getEndDate().isBefore(java.time.LocalDate.now())) {
            throw new BusinessException("This class has already ended.");
        }

        if (registrationRepository.existsByStudentIdAndClassIdAndStatusNotIn(
                studentId, classId, RegistrationStatus.WITHOUT_SEAT)) {
            throw new BusinessException("Student has already registered for this class.");
        }

        // Lớp đầy → vào hàng chờ thay vì bị từ chối; có chỗ trống sẽ được mời (SeatWaitlistService).
        boolean waitlisted = seatWaitlistService.isFull(classEntity);
        var request = RegistrationRequest.builder()
                .studentId(studentId)
                .classId(classId)
                .parentId(parentId)
                .partnerId(classEntity.getPartnerId())
                .status(waitlisted ? RegistrationStatus.WAITLISTED : RegistrationStatus.PENDING)
                .build();

        snapshotAcademicTerms(request, classEntity);

        var saved = registrationRepository.save(request);
        if (waitlisted) seatWaitlistService.notifyWaitlisted(saved, classEntity);
        notifyStaffAboutNewRegistration(classEntity, student);
        log.info("Registration created: student={}, class={}", studentId, classId);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationTerms registrationTerms(Integer studentId, Integer classId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer classRootId = resolveRootTenantId(clazz.getPartnerId());
        if (student.getRootTenantId() == null || !student.getRootTenantId().equals(classRootId)) {
            throw new ResourceNotFoundException("Class not found.");
        }
        TermsBundle bundle = termsFor(clazz);
        List<Integer> sourceIds = java.util.stream.StreamSupport.stream(bundle.sourceIds().spliterator(), false)
                .map(JsonNode::asInt).toList();
        return new RegistrationTerms(bundle.version(), bundle.terms().deepCopy(), sourceIds);
    }

    @Override
    @Transactional
    public RegistrationRequest registerClassAccepted(Integer studentId, Integer classId, Integer parentId,
                                                     boolean termsAccepted, String termsVersion) {
        if (!termsAccepted) throw new BusinessException("TERMS_REQUIRED", "Academic terms must be accepted.");
        RegistrationRequest request = registerClass(studentId, classId, parentId);
        if (!request.getTermsVersion().equals(termsVersion)) {
            throw new BusinessException("TERMS_VERSION_CHANGED", "Academic terms changed. Review and accept the latest version.");
        }
        request.setTermsAcceptedAt(LocalDateTime.now());
        request.setTermsAcceptedBy(parentId);
        return registrationRepository.save(request);
    }

    /**
     * Partner duyệt đơn — PENDING → PAID. State transition in entity.
     *
     * <p><b>WHY báo cho phụ huynh ở đây?</b> Từ Pha 3 phụ huynh TỰ đăng ký được, nên
     * họ là người đang chờ kết quả. Trước đây mọi đơn đều do staff nhập hộ nên không
     * ai cần biết. Thiếu bước này thì đơn tự đăng ký rơi vào im lặng và phụ huynh
     * phải tự mở app đoán xem đã được duyệt chưa.</p>
     *
     * <p>Chưa nói số tiền ở đây vì lúc duyệt CHƯA có khoản thu — staff còn phải chọn
     * gói học phí ở bước sau. Thông báo kèm số tiền nằm ở
     * {@code TuitionChargeServiceImpl.generateForRegistration}.</p>
     */
    @Override
    @Transactional
    public void approve(Integer requestId, Integer partnerId) {
        approve(requestId, partnerId, null);
    }

    @Override
    @Transactional
    public void approve(Integer requestId, Integer partnerId, String capacityOverrideReason) {
        var request = findOwnedRequest(requestId, partnerId);
        // Chỉ kiểm sĩ số / quota với đơn đang chờ duyệt; đơn ở trạng thái khác để entity.approve() báo lỗi như cũ.
        if (request.isPending()) {
            assertSeatAvailable(request, capacityOverrideReason);
            assertNoScheduleClash(request);
            assertQuotaForReturningStudent(request, partnerId);
        }
        // Duyệt = giữ chỗ có hạn; hết hạn mà chưa trả tiền thì job nhả chỗ (SeatHoldExpiryJob).
        int effectiveSeatHoldHours = seatHoldHoursFor(request);
        request.approve(effectiveSeatHoldHours > 0 ? LocalDateTime.now().plusHours(effectiveSeatHoldHours) : null);
        registrationRepository.save(request);
        notifyParent(request, ParentNotificationI18n.Key.REG_APPROVED_TITLE,
                ParentNotificationI18n.Key.REG_APPROVED_BODY);
        log.info("Registration approved: id={}", requestId);
    }

    /**
     * Duyệt đơn = giữ chỗ chờ tiền, nên sĩ số tính cả học viên đang học lẫn đơn đã duyệt chưa trả tiền (PAID).
     * Trước đây không chỗ nào chặn: lớp 10 chỗ nhận được 15 đơn, app chỉ hiện nhãn "đầy".
     *
     * <p>Khoá dòng lớp trước khi đếm để hai đơn cùng duyệt vào chỗ cuối không cùng thấy "còn 1 chỗ". Chủ trung tâm
     * vượt được khi nhập lý do — lý do ghi vào ghi chú đơn để còn dấu vết.</p>
     */
    private void assertSeatAvailable(RegistrationRequest request, String capacityOverrideReason) {
        ClassEntity clazz = classRepository.findByIdForUpdate(request.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        if (!clazz.isAcceptingEnrollments()) {
            throw new BusinessException("This class is closed and no longer accepts new registrations.");
        }
        Integer capacity = clazz.getCapacity();
        if (capacity == null || capacity <= 0) return; // không giới hạn sĩ số

        long taken = classOccupancy.permanentSeatsTaken(clazz.getId());
        if (taken < capacity) return;

        if (capacityOverrideReason != null && !capacityOverrideReason.isBlank()) {
            String line = "Capacity override (" + taken + "/" + capacity + "): " + capacityOverrideReason.strip();
            request.setNote(request.getNote() == null || request.getNote().isBlank()
                    ? line : request.getNote() + "\n" + line);
            log.warn("Registration {} approved over capacity {}/{} — reason: {}",
                    request.getId(), taken, capacity, capacityOverrideReason);
            return;
        }
        throw new BusinessException("CLASS_FULL",
                "This class is full (%d of %d seats taken or reserved).".formatted(taken, capacity));
    }

    /** TC-B-03: a seat is not reserved in a class that meets while the student is in another one. */
    private void assertNoScheduleClash(RegistrationRequest request) {
        var clashing = registrationRepository.findClashingClassNames(
                request.getStudentId(), request.getClassId(), java.time.LocalDate.now());
        if (!clashing.isEmpty()) {
            throw new BusinessException("STUDENT_SCHEDULE_CONFLICT",
                    "The student's timetable overlaps with: " + String.join(", ", clashing) + ".");
        }
    }

    /** TC-B-08: 1-based place in the class queue; null when the registration is not waiting. */
    private Integer waitlistPosition(RegistrationRequest r) {
        return r.isWaitlisted()
                ? (int) registrationRepository.countQueuedAhead(r.getClassId(), r.getCreatedAt(), r.getId()) + 1
                : null;
    }

    /**
     * Học viên chưa ở trạng thái "đang học" (đã học xong / đã nghỉ / bảo lưu) khi vào lớp mới sẽ được đặt lại thành
     * "đang học" và ăn quota học viên của gói. Kiểm ở lúc DUYỆT — trước khi nhận tiền: kiểm lúc thu tiền thì phụ huynh
     * đã trả mà đơn lại không vào lớp được.
     */
    private void assertQuotaForReturningStudent(RegistrationRequest request, Integer callerPartnerId) {
        Student student = studentRepository.findById(request.getStudentId()).orElse(null);
        if (student == null || StudentStatus.CURRENTLY_STUDYING.equals(student.getStatus())) return;
        quotaValidator.assertCanAdd(QuotaResource.STUDENT, callerPartnerId);
    }

    /**
     * Báo phụ huynh về một bước của đơn. Im lặng bỏ qua khi thiếu dữ kiện (đơn do staff nhập hộ không gắn phụ huynh,
     * phụ huynh chưa có tài khoản app) — không được để việc gửi thông báo làm hỏng nghiệp vụ.
     *
     * @param bodyArgs sau tên lớp (luôn là đối số đầu tiên của nội dung), vd. lý do từ chối
     */
    private void notifyParent(RegistrationRequest registration, ParentNotificationI18n.Key titleKey,
                              ParentNotificationI18n.Key bodyKey, Object... bodyArgs) {
        try {
            if (registration.getParentId() == null) return;
            var parent = parentRepository.findById(registration.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;

            Integer rootTenantId = partnerRepository.findById(registration.getPartnerId())
                    .map(Partner::resolveTenantRootId)
                    .orElse(null);
            if (rootTenantId == null) return;

            String className = classRepository.findById(registration.getClassId())
                    .map(ClassEntity::getClassName).orElse("");
            Object[] args = new Object[bodyArgs.length + 1];
            args[0] = className == null ? "" : className;
            System.arraycopy(bodyArgs, 0, args, 1, bodyArgs.length);

            String lang = tenantLanguageService.uiLangFor(rootTenantId);
            notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                    ParentNotificationI18n.t(lang, titleKey),
                    ParentNotificationI18n.t(lang, bodyKey, args),
                    null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo đơn {} cho phụ huynh: {}", registration.getId(), ex.getMessage());
        }
    }

    /** Partner từ chối — PENDING → CANCELLED. */
    @Override
    @Transactional
    public void reject(Integer requestId, Integer partnerId, String reason) {
        var request = findOwnedRequest(requestId, partnerId);
        request.reject(reason); // Rich Domain: entity enforces PENDING guard
        registrationRepository.save(request);
        notifyParent(request, ParentNotificationI18n.Key.REG_REJECTED_TITLE,
                ParentNotificationI18n.Key.REG_REJECTED_BODY, reason == null ? "" : reason);
        // Từ chối một đơn đang giữ chỗ cho lời mời hàng chờ thì chỗ đó chuyển cho người kế.
        reopenLeadAfterLostSeat(request, "the order was rejected: " + (reason == null ? "" : reason));
        seatWaitlistService.offerFreeSeats(request.getClassId());
        log.info("Registration rejected: id={}", requestId);
    }

    /**
     * Huỷ đơn đã duyệt mà chưa thu tiền. Trước đây đây là ngõ cụt (không huỷ, không xoá, không hết hạn).
     *
     * <p>Thứ tự khoá: charge → registration, đúng thứ tự của {@link #confirmInvoice} và luồng cổng
     * (TuitionChargeServiceImpl.applyOnlinePayment) — đảo thứ tự ở một luồng sẽ deadlock khi phụ huynh vừa trả vừa
     * staff vừa huỷ cùng một đơn.</p>
     *
     * <p>Link thanh toán đã phát cho phụ huynh bị huỷ phía mình; link phía vendor vẫn sống nên nếu phụ huynh vẫn
     * trả thì khoản đó vào sổ "tiền chưa áp được" (UnappliedPaymentService) để kế toán xử lý, không biến mất.</p>
     */
    @Override
    @Transactional
    public void cancelAwaitingPayment(Integer requestId, Integer partnerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("A reason is required to cancel an order.");
        }
        var dueCharge = tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(requestId, TuitionChargeStatus.DUE)
                .orElse(null);
        if (dueCharge != null && tuitionChargeAllocations.existsByChargeId(dueCharge.getId())) {
            throw new BusinessException("TUITION_INSTALLMENT_REFUND_REQUIRED",
                    "This order has installment receipts. Refund or credit them before cancelling it.");
        }
        var request = findOwnedRequestForUpdate(requestId, partnerId);
        if (!request.isPaid()) {
            throw new BusinessException(
                    "Only approved orders that are still awaiting payment can be cancelled this way.");
        }
        request.cancelAwaitingPayment(reason.strip());
        registrationRepository.save(request);
        int charges = paymentCleanup.cancelOpenChargesAndIntents(requestId);
        notifyParent(request, ParentNotificationI18n.Key.REG_CANCELLED_TITLE,
                ParentNotificationI18n.Key.REG_CANCELLED_BODY, reason.strip());
        reopenLeadAfterLostSeat(request, "the order was cancelled: " + reason.strip());
        seatWaitlistService.offerFreeSeats(request.getClassId());
        log.info("Registration cancelled while awaiting payment: id={}, cancelledCharges={}", requestId, charges);
    }

    /**
     * Nhả chỗ của một đơn đã duyệt mà quá hạn giữ chỗ chưa trả tiền (PAID → EXPIRED). Job hằng giờ gọi từng đơn, mỗi đơn
     * một transaction: một đơn lỗi không làm hỏng cả lô.
     *
     * <p>Thứ tự khoá charge → registration như {@link #cancelAwaitingPayment}. Sau khi khoá phải kiểm lại: trong lúc job
     * chờ khoá, phụ huynh có thể vừa trả xong (đơn CONFIRMED) hoặc staff vừa gia hạn.</p>
     *
     * @return true nếu đã nhả chỗ
     */
    @Override
    @Transactional
    public boolean expireAwaitingPayment(Integer requestId) {
        LocalDateTime now = LocalDateTime.now();
        var dueCharge = tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(requestId, TuitionChargeStatus.DUE)
                .orElse(null);
        if (dueCharge != null && tuitionChargeAllocations.existsByChargeId(dueCharge.getId())) {
            return false; // partial money exists; a human must refund it first
        }
        var request = registrationRepository.findByIdForUpdate(requestId).orElse(null);
        if (request == null || !request.isPaid()
                || request.getHoldExpiresAt() == null || !request.getHoldExpiresAt().isBefore(now)) {
            return false;
        }
        if (seatHoldPaymentGraceMinutes > 0
                && paymentCleanup.hasRecentPendingIntent(requestId, now.minusMinutes(seatHoldPaymentGraceMinutes))) {
            return false;
        }
        request.expire();
        registrationRepository.save(request);
        int charges = paymentCleanup.cancelOpenChargesAndIntents(requestId);
        notifyParent(request, ParentNotificationI18n.Key.REG_EXPIRED_TITLE, ParentNotificationI18n.Key.REG_EXPIRED_BODY);
        reopenLeadAfterLostSeat(request, "the seat hold expired without payment.");
        seatWaitlistService.offerFreeSeats(request.getClassId());
        log.info("Seat hold expired: registration={}, cancelledCharges={}", requestId, charges);
        return true;
    }

    /**
     * Phụ huynh nhận chỗ được mời từ hàng chờ: đơn thành "đã duyệt, chờ tiền" với hạn giữ chỗ mới — staff chọn gói học
     * phí tiếp như mọi đơn đã duyệt. Chỗ đã được giữ từ lúc mời nên không kiểm sĩ số lại.
     */
    @Override
    @Transactional
    public void acceptSeatOffer(Integer requestId, Integer parentId) {
        var request = findParentRequestForUpdate(requestId, parentId);
        if (!request.hasLiveOffer(LocalDateTime.now())) {
            throw new BusinessException("OFFER_EXPIRED", "This seat offer is no longer open.");
        }
        assertQuotaForReturningStudent(request, request.getPartnerId());
        int effectiveSeatHoldHours = seatHoldHoursFor(request);
        request.acceptOffer(effectiveSeatHoldHours > 0 ? LocalDateTime.now().plusHours(effectiveSeatHoldHours) : null);
        registrationRepository.save(request);
        notifyParent(request, ParentNotificationI18n.Key.REG_APPROVED_TITLE, ParentNotificationI18n.Key.REG_APPROVED_BODY);
        classRepository.findById(request.getClassId()).flatMap(c -> studentRepository.findById(request.getStudentId())
                .map(s -> { notifyStaffAboutNewRegistration(c, s); return c; }));
        log.info("Waitlist offer accepted: registration={}", requestId);
    }

    @Override
    @Transactional
    public void declineSeatOffer(Integer requestId, Integer parentId) {
        var request = findParentRequestForUpdate(requestId, parentId);
        if (!request.isWaitlisted()) {
            throw new BusinessException("Only a waitlisted registration can be declined this way.");
        }
        request.declineOffer("Declined by the parent");
        registrationRepository.save(request);
        // Từ chối chỗ được mời nhả chỗ đó cho người kế.
        seatWaitlistService.offerFreeSeats(request.getClassId());
        log.info("Waitlist offer declined: registration={}", requestId);
    }

    private RegistrationRequest findParentRequestForUpdate(Integer requestId, Integer parentId) {
        var request = registrationRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration request not found."));
        // 404 (không 403) khi đơn của phụ huynh khác: không lộ đơn có tồn tại hay không.
        if (request.getParentId() == null || !request.getParentId().equals(parentId)) {
            throw new ResourceNotFoundException("Registration request not found.");
        }
        return request;
    }

    /** Lead đã chốt nhưng đơn không đi tới nhập học (hết hạn / huỷ / từ chối) → quay về "đã tư vấn" + việc gọi lại cho SALES.*/
    private void reopenLeadAfterLostSeat(RegistrationRequest request, String reason) {
        leadFunnelService.returnToConsulted(request.getLeadId(), reason);
    }

    @Override
    @Transactional
    public void extendSeatHold(Integer requestId, Integer partnerId, int hours) {
        if (hours <= 0 || hours > 24 * 30) {
            throw new BusinessException("The extension must be between 1 hour and 30 days.");
        }
        var request = findOwnedRequestForUpdate(requestId, partnerId);
        if (!request.isPaid()) {
            throw new BusinessException("Only approved orders that are still awaiting payment can be extended.");
        }
        // Từ hạn hiện tại nếu còn hiệu lực, từ bây giờ nếu đã quá hạn nhưng job chưa kịp nhả.
        LocalDateTime base = request.getHoldExpiresAt() != null && request.getHoldExpiresAt().isAfter(LocalDateTime.now())
                ? request.getHoldExpiresAt() : LocalDateTime.now();
        request.extendHold(base.plusHours(hours));
        registrationRepository.save(request);
        log.info("Seat hold extended: registration={}, until={}", requestId, request.getHoldExpiresAt());
    }

    @Override
    @Transactional
    public Integer enrollWithoutPayment(Integer studentId, Integer classId, String reason, Integer actorUserId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        Integer classRootId = resolveRootTenantId(clazz.getPartnerId());
        if (student.getRootTenantId() == null || !student.getRootTenantId().equals(classRootId)) {
            throw new ResourceNotFoundException("Class not found.");
        }
        if (!clazz.isAcceptingEnrollments()) {
            throw new BusinessException("This class is closed and no longer accepts new registrations.");
        }
        if (registrationRepository.existsByStudentIdAndClassIdAndStatusNotIn(studentId, classId, RegistrationStatus.WITHOUT_SEAT)) {
            throw new BusinessException("Student has already registered for this class.");
        }
        Integer ownerNode = clazz.getPartnerId();
        var request = RegistrationRequest.builder()
                .studentId(studentId).classId(classId).parentId(student.getParentId()).partnerId(ownerNode)
                .status(RegistrationStatus.PENDING).requestedAt(LocalDateTime.now())
                .note(reason == null || reason.isBlank() ? null : reason.strip())
                .build();
        snapshotAcademicTerms(request, clazz);
        request = registrationRepository.save(request);

        // Cùng đường duyệt như mọi đơn: kiểm sĩ số (khoá dòng lớp) và quota; rồi xác nhận với hoá đơn 0 đồng.
        approve(request.getId(), ownerNode);
        var locked = findOwnedRequestForUpdate(request.getId(), ownerNode);
        applyConfirmedPayment(locked, ownerNode,
                new InvoiceContent(BigDecimal.ZERO, reason, null, false, null, null, null, null, null),
                new PaymentEvidence(null, null, null, null, null, null, actorUserId, null, null), true);
        log.info("Registration without payment: id={}, student={}, class={}", locked.getId(), studentId, classId);
        return locked.getId();
    }

    /**
     * Huỷ registration đã CONFIRMED (student nghỉ học giữa chừng).
     * <p>
     * Story:
     *  1. Transition CONFIRMED → CANCELLED (Rich Domain guard).
     *  2. Revoke bundled pass chưa scan (pass đã scan giữ làm audit).
     *  3. Mark StudentClass withdrawn (soft-delete, không hard-remove vì cần
     *     audit "đã từng học lớp này, nghỉ ngày X").
     * <p>
     * <b>WHY KHÔNG ghi reversal vào Invoice ở đây?</b> Hoàn tiền là quyết định
     * riêng của Partner (full refund / partial / không refund). Sẽ là endpoint
     * kế toán riêng, chạm Invoice + Wallet — tách bạch concern.
     */
    @Override
    @Transactional
    public void cancelConfirmed(Integer requestId, Integer partnerId, String reason) {
        cancelConfirmedInternal(requestId, partnerId, reason, true);
    }

    @Override
    @Transactional
    public void cancelConfirmedKeepingRevenue(Integer requestId, Integer partnerId, String reason) {
        cancelConfirmedInternal(requestId, partnerId, reason, false);
    }

    private void cancelConfirmedInternal(Integer requestId, Integer partnerId, String reason, boolean reverseRevenue) {
        var request = findOwnedRequest(requestId, partnerId);
        if (reverseRevenue && invoiceRepository.findByRegistrationRequestId(requestId).stream()
                .anyMatch(i -> i.getStatus()==InvoiceStatus.CONFIRMED && (i.getPaymentMethod()==InvoicePaymentMethod.TUITION_CREDIT
                        || i.getTuitionCreditChargeId()!=null))
                || reverseRevenue && invoiceRepository.existsByMoovPassKeyRegistrationRequestIdAndTuitionCreditTopupIdIsNotNullAndStatus(
                        requestId,InvoiceStatus.CONFIRMED)) {
            throw new BusinessException("TUITION_CREDIT_EXIT_REQUIRED","Use enrollment withdrawal to return this tuition credit to its ledger.");
        }
        // TC-E-02: đã thu tiền thật (hoá đơn CONFIRMED có số tiền > 0) thì không đảo doanh thu âm thầm — charge vẫn PAID,
        // hoá đơn vẫn CONFIRMED, không có bản ghi hoàn tiền/credit. Bắt đi luồng rút lớp để chọn REFUND hoặc CREDIT.
        if (reverseRevenue && invoiceRepository.findByRegistrationRequestId(requestId).stream()
                .anyMatch(i -> i.getStatus()==InvoiceStatus.CONFIRMED && i.getAmount()!=null
                        && i.getAmount().signum()>0)) {
            throw new BusinessException("PAID_REGISTRATION_EXIT_REQUIRED",
                    "This registration is already paid. Use enrollment withdrawal to refund it or turn it into credit.");
        }
        request.cancelAfterConfirmed(reason); // Rich Domain: guard CONFIRMED
        registrationRepository.save(request);

        int revokedCount = moovPassKeyService.revokeBundledForRegistration(requestId, reason);
        // Rút khỏi lớp qua EnrollmentService: đổi trạng thái ghi danh + ghi nhật ký (lý do huỷ) + giữ trạng thái học viên.
        enrollmentService.withdraw(request.getStudentId(), request.getClassId(), reason, null);
        // Link thanh toán còn chờ của đơn này (phiếu thu đã PAID nhưng có thể còn link cũ) không được hiện nữa.
        paymentCleanup.cancelPendingIntents(requestId);
        notifyParent(request, ParentNotificationI18n.Key.REG_CANCELLED_TITLE,
                ParentNotificationI18n.Key.REG_CANCELLED_BODY, reason == null ? "" : reason);

        // Reversal vao ledger — ghi entry doi dau cua REGISTRATION_FEE goc.
        // Theo quyet dinh nghiep vu: cancel = ghi reversal ngay, khong cho
        // den khi accounting approve refund (giu doanh thu net = 0 ngay).
        if (reverseRevenue) {
            revenueLedgerService.recordRegistrationReversal(request, reason);
        }
        // Học viên rút lớp nhả một chỗ → mời người đầu hàng chờ.
        seatWaitlistService.offerFreeSeats(request.getClassId());

        log.info("Registration cancelled after confirmation: id={}, revokedPasses={}",
                requestId, revokedCount);
    }

    /**
     * THE CRITICAL WORKFLOW — ConfirmInvoice.
     * <p>
     * Story:
     * 1. Find the registration request
     * 2. Upload payment proof (if provided)
     * 3. Snapshot bank info for audit trail
     * 4. Create Invoice with CONFIRMED status
     * 5. Transition registration: PAID → CONFIRMED (Rich Domain)
     * 6. Create StudentClass association (enroll student in class)
     */
    @Override
    @Transactional
    public void confirmInvoice(ConfirmInvoiceRequest req, MultipartFile proof, Integer partnerId, User caller) {
        // Khoá charge (nếu registration này có 1 khoản TuitionCharge đang DUE
        // — Pha 2, docs/TUITION_PLAN.md) TRƯỚC KHI khoá registration — PHẢI
        // đúng thứ tự với luồng cổng (TuitionChargeServiceImpl.applyOnlinePayment:
        // charge → registration). Đảo thứ tự ở 1 trong 2 luồng sẽ deadlock khi
        // luồng tay (staff) và luồng cổng (PH tự trả) đụng CÙNG LÚC 1 cặp
        // (charge, registration) — mỗi bên giữ 1 khoá, chờ khoá còn lại.
        // Optional.empty() (registration không có charge nào, chiếm đa số ở
        // luồng cũ) → không khoá gì, chi phí bằng 0.
        var dueCharge = tuitionChargeRepository
                .findByRegistrationRequestIdAndStatusForUpdate(req.registrationRequestId(), TuitionChargeStatus.DUE)
                .orElse(null);

        var registration = findOwnedRequestForUpdate(req.registrationRequestId(), partnerId);

        // ROLE-AUDIT P0-11 (Đợt D): staff chỉ gõ tay được số tiền khi đơn ĐÃ có khoản
        // thu (xem javadoc assertAmountAllowedForRegistration).
        assertAmountAllowedForRegistration(partnerId, caller, dueCharge, req.amount(), req.note());

        // Endpoint này là luồng TAY. Cổng online đi qua webhook → applyOnlinePayment.
        InvoicePaymentMethod method = req.effectiveMethod();
        if (!method.isManual()) {
            throw new BusinessException("Payment method " + method + " can only be recorded through the payment gateway.");
        }

        // BANK_TRANSFER: bắt buộc chọn tài khoản nhận tiền + đính kèm chứng từ.
        // WHY server-side (không chỉ FE): confirmInvoice ghi doanh thu vào ledger
        // + phát hành MoovPass → phải có audit trail thanh toán đầy đủ, không cho
        // bypass qua API trực tiếp. CASH (đợt A): không có STK nhận, biên lai optional.
        boolean bankTransfer = method == InvoicePaymentMethod.BANK_TRANSFER;
        if (bankTransfer && req.bankAccountIndex() == null) {
            throw new BusinessException("Please select the receiving bank account.");
        }
        if (bankTransfer && (proof == null || proof.isEmpty())) {
            throw new BusinessException("Please attach the bank transfer receipt.");
        }

        // Kiểm mã số thuế TRƯỚC khi lưu ảnh chứng từ: từ chối thì không để lại file mồ côi.
        assertTaxCode(req.invoiceRequested(), req.taxCode(), registration.getPartnerId());
        String proofUrl = proof != null && !proof.isEmpty() ? uploadPaymentProof(proof) : null;
        Integer ownerPartnerId = registration.getPartnerId();
        // Danh sách bank trên form được load theo scope của caller; snapshot phải
        // dùng cùng scope để bankAccountIndex không trỏ nhầm tài khoản.
        BankAccount bankSnapshot = bankTransfer ? snapshotBankInfo(partnerId, req.bankAccountIndex()) : null;
        PaymentSenderInfo sender = PaymentSenderInfo.of(req.senderName(), req.senderBank(),
                req.senderAccountLast4(), req.transferredAt(), req.transferRef());

        InvoiceContent content = new InvoiceContent(req.amount(), req.note(), req.sessions(),
                req.invoiceRequested(), req.companyName(), req.taxCode(), req.invoiceAddress(), req.invoiceEmail(),
                dueCharge != null ? dueCharge.getCurrencyCode() : null);
        // L5: tiền nằm ở chủ STK vừa hiện trên form (cùng partnerId với snapshot), hoặc ở
        // quầy của node đang xác nhận nếu là tiền mặt.
        Integer custodianNodeId = bankAccountService.resolveManualCustodianId(partnerId, method);
        Invoice invoice = applyConfirmedPayment(registration, ownerPartnerId, content,
                PaymentEvidence.manual(method, proofUrl, bankSnapshot, sender, caller.getId(), custodianNodeId),
                true);

        // PH có thể đã chờ trả online (charge DUE) nhưng staff xác nhận tay
        // trước (chuyển khoản trực tiếp, ngoài luồng cổng) — settle charge
        // luôn kẻo app tiếp tục hiện badge "cần thanh toán" cho khoản đã thu.
        if (dueCharge != null) {
            dueCharge.setStatus(TuitionChargeStatus.PAID);
            dueCharge.setPaidAt(LocalDateTime.now());
            dueCharge.setInvoiceId(invoice.getId());
            tuitionChargeRepository.save(dueCharge);
            log.info("Tuition charge {} settled via manual confirmInvoice (registration={})",
                    dueCharge.getId(), registration.getId());
        }
    }

    @Override
    @Transactional
    public void finalizeInstallmentPayoff(Integer chargeId, Integer lastInvoiceId) {
        TuitionCharge charge = tuitionChargeRepository.findById(chargeId).orElse(null);
        if (charge == null || charge.getRegistrationRequestId() == null || charge.getStatus() != TuitionChargeStatus.PAID) return;
        charge.setInvoiceId(lastInvoiceId);
        tuitionChargeRepository.save(charge);
        RegistrationRequest registration = registrationRepository.findByIdForUpdate(charge.getRegistrationRequestId()).orElse(null);
        if (registration == null || registration.getStatus() != RegistrationStatus.PAID) return;
        registration.confirmPayment();
        registrationRepository.save(registration);
        leadFunnelService.markEnrolled(registration.getLeadId());
        paymentCleanup.cancelPendingIntents(registration.getId());
        enrollStudentInClass(registration);
        log.info("Installment payoff finalized: charge={}, registration={}, invoice={}",
                chargeId, registration.getId(), lastInvoiceId);
    }

    /**
     * Đơn tiền tệ cho một link thanh toán tạo từ registration.
     *
     * <p><b>WHY phải suy ra thay vì có sẵn một cột?</b> Luồng registration là luồng CŨ:
     * staff gõ số tiền bằng tay, và cả {@code registration_requests} lẫn {@code invoices}
     * đều không có cột currency vì trước 2026-09-07 mọi thứ mặc nhiên là VND. Từ khi
     * center quốc tế nối Stripe, gửi cứng "VND" cho một center Singapore sẽ tạo đơn
     * 500.000 VND thay vì 500 SGD — sai đúng ba bậc, Stripe vẫn nhận.</p>
     *
     * <p>Thứ tự suy ra, từ đáng tin nhất xuống:</p>
     * <ol>
     *   <li><b>TuitionCharge gắn với đơn</b> — có currency thật do chính bảng giá sinh ra.</li>
     *   <li><b>Country của partner</b> — dùng khi staff gõ tay không qua bảng giá.</li>
     *   <li><b>VND</b> — partner chưa khai country (dữ liệu cũ, gần như chắc chắn là VN).</li>
     * </ol>
     *
     * <p>Kết quả luôn được {@code gateway.supportsCurrency} kiểm lại ở nơi gọi, nên đoán
     * sai sẽ dừng ở một thông báo rõ ràng cho staff chứ không thu nhầm tiền.</p>
     */
    private String resolvePaymentCurrency(Integer registrationRequestId, Integer ownerPartnerId) {
        return tuitionChargeRepository.findFirstByRegistrationRequestIdOrderByCreatedAtDesc(registrationRequestId)
                .map(TuitionCharge::getCurrencyCode)
                .filter(c -> c != null && !c.isBlank())
                .orElseGet(() -> partnerRepository.findById(ownerPartnerId)
                        .map(Partner::getCountry)
                        .filter(c -> c != null && !c.isBlank())
                        .map(CurrencyResolver::fromCountry)
                        .orElse("VND"));
    }

    /**
     * ROLE-AUDIT P0-11 (Đợt D): staff gõ tay số tiền ở {@code confirmInvoice} /
     * {@code createPaymentIntent} — 2 trong 5 đường phát hiện lúc khảo sát trước P0-10
     * (xem ROLE-FIX-LOG.md, mục "kiểm thêm đường sửa thẳng số tiền").
     *
     * <p>Quyết định (22/09/2026): đơn KHÔNG có {@code TuitionCharge} DUE — staff bị
     * chặn hoàn toàn (403), không có "giá gốc" nào trong hệ thống để so; phải tạo
     * khoản thu (chọn gói học phí) trước. Đơn ĐÃ có charge — staff gõ được, nhưng số
     * tiền không được thấp hơn {@code charge.baseAmount} quá
     * {@link FinanceSettings#effectiveMaxDiscountPercentForStaff()}%, bắt buộc lý do
     * (tái dùng field {@code note} — request không có field lý do riêng, mirror cách
     * P0-10 tái dùng {@code TopUpSessionsRequest.note}). Chủ trường không giới hạn ở
     * cả 2 trường hợp.</p>
     */
    private void assertAmountAllowedForRegistration(Integer partnerId, User caller, TuitionCharge dueCharge,
                                                     BigDecimal amount, String note) {
        if (callerContextService.resolve(caller).isOwner()) return;
        if (dueCharge == null) {
            throw new ForbiddenException("Only the school owner can enter an amount manually when the order has no charge. "
                    + "Please create a charge (choose a tuition plan) for this order first.");
        }
        if (amount == null) return;
        BigDecimal baseAmount = dueCharge.getBaseAmount();
        if (baseAmount == null) return;
        BigDecimal discount = baseAmount.subtract(amount);
        if (discount.signum() <= 0) return; // amount >= baseAmount — không phải giảm giá.
        if (note == null || note.isBlank()) {
            throw new BusinessException("Please enter a reason when applying a discount.");
        }
        int maxPercent = financeSettingsService.getForTree(partnerId).effectiveMaxDiscountPercentForStaff();
        BigDecimal maxDiscount = baseAmount.multiply(BigDecimal.valueOf(maxPercent))
                .divide(BigDecimal.valueOf(100), RoundingMode.HALF_UP);
        if (discount.compareTo(maxDiscount) > 0) {
            throw new ForbiddenException(
                    ("Staff can discount at most %d%% of the charge amount. Larger discounts require the school owner.")
                            .formatted(maxPercent));
        }
    }

    /**
     * Tạo link thanh toán online (PayOS/VNPAY/Stripe) cho đơn đã PAID — Bước 1 (staff
     * chốt số tiền bằng tay, xem TuitionPaymentIntent javadoc). id vừa tạo dùng thẳng
     * làm orderCode gửi cổng — không cần sinh mã riêng.
     */
    @Override
    @Transactional
    public PaymentIntentResponse createPaymentIntent(Integer registrationRequestId,
                                                       CreatePaymentIntentRequest req, Integer partnerId, User caller) {
        var registration = findOwnedRequest(registrationRequestId, partnerId);
        if (registration.getStatus() != RegistrationStatus.PAID) {
            throw new BusinessException("Payment links can only be created for approved (PAID) orders.");
        }

        // ROLE-AUDIT P0-11 (Đợt D): staff chỉ gõ tay được số tiền khi đơn ĐÃ có khoản
        // thu (xem javadoc assertAmountAllowedForRegistration).
        var dueCharge = tuitionChargeRepository
                .findByRegistrationRequestIdAndStatus(registrationRequestId, TuitionChargeStatus.DUE)
                .orElse(null);
        assertAmountAllowedForRegistration(partnerId, caller, dueCharge, req.amount(), req.note());

        // Payment/invoice thuộc chi nhánh sở hữu registration, kể cả khi root là
        // người thao tác. Gateway resolver sẽ fallback lên cấu hình root nếu zone
        // chưa kết nối online payment riêng.
        Integer ownerPartnerId = registration.getPartnerId();
        assertTaxCode(req.invoiceRequested(), req.taxCode(), ownerPartnerId);

        // Resolve TRƯỚC khi dựng intent để cột provider ghi đúng vendor thật sự thu
        // tiền (center có thể đã chuyển từ PayOS sang VNPAY) — trước đây hardcode PAYOS.
        var resolved = tuitionGatewayResolver.resolveFor(ownerPartnerId);

        String currency = resolvePaymentCurrency(registrationRequestId, ownerPartnerId);
        if (!resolved.gateway().supportsCurrency(currency)) {
            throw new BusinessException("The center's payment gateway cannot collect " + currency + ".");
        }

        TuitionPaymentIntent intent = TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.REGISTRATION)
                .sourceRefId(registrationRequestId)
                .partnerId(ownerPartnerId)
                .provider(resolved.gateway().provider())
                .gatewayPartnerId(resolved.ownerPartnerId()) // L5: merchant nhận tiền
                .amount(req.amount())
                .currencyCode(currency)
                .sessions(req.sessions())
                .note(req.note())
                .invoiceRequested(Boolean.TRUE.equals(req.invoiceRequested()))
                .companyName(req.companyName())
                .taxCode(req.taxCode())
                .invoiceAddress(req.invoiceAddress())
                .invoiceEmail(req.invoiceEmail())
                .build();
        intent = tuitionPaymentIntentRepository.save(intent); // flush id để dùng làm orderCode

        var checkout = resolved.gateway().createCheckout(
                TuitionCheckoutRequest.builder()
                        .orderCode(intent.getId())
                        .amount(req.amount())
                        .currency(currency)
                        .description("Hoc phi")
                        .returnUrl(payOsReturnUrl)
                        .cancelUrl(payOsCancelUrl)
                        .build(),
                resolved.credentials());

        intent.setCheckoutUrl(checkout.checkoutUrl());
        intent.setPaymentLinkId(checkout.paymentLinkId());
        tuitionPaymentIntentRepository.save(intent);

        log.info("Payment intent created: id={}, registration={}, amount={}",
                intent.getId(), registrationRequestId, req.amount());

        notifyParentAboutPaymentLink(registration, ownerPartnerId, req.amount(), currency);

        return new PaymentIntentResponse(intent.getId(), checkout.checkoutUrl(), checkout.qrCode());
    }

    /**
     * Báo phụ huynh có link thanh toán mới — best-effort, KHÔNG chặn việc tạo
     * link nếu thiếu thông tin (đơn không gắn parent, parent chưa có tài
     * khoản...). Xem NotificationService.notifyParentUser javadoc cho lý do
     * cần method riêng thay vì tái dùng NotificationService.send.
     */

    private void notifyParentAboutPaymentLink(RegistrationRequest registration, Integer ownerPartnerId,
                                              BigDecimal amount, String currencyCode) {
        if (registration.getParentId() == null) return;
        var parent = parentRepository.findById(registration.getParentId()).orElse(null);
        if (parent == null || parent.getUserId() == null) return;

        Integer rootTenantId = partnerRepository.findById(ownerPartnerId)
                .map(Partner::resolveTenantRootId)
                .orElse(null);
        if (rootTenantId == null) return;

        String className = registration.getClassEntity() != null
                ? registration.getClassEntity().getClassName() : "";
        String lang = tenantLanguageService.uiLangFor(rootTenantId);
        notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.TUITION_DUE_TITLE),
                ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.TUITION_DUE_BODY,
                        className, ParentNotificationI18n.formatMoney(amount, currencyCode, lang)),
                null);
    }

    /**
     * Áp 1 giao dịch cổng ĐÃ VERIFY chữ ký vào đúng intent — xem
     * RegistrationService javadoc cho hợp đồng đầy đủ (idempotent, amount
     * mismatch → không áp dụng).
     */
    @Override
    public TuitionPaymentSourceType sourceType() {
        return TuitionPaymentSourceType.REGISTRATION;
    }

    @Override
    @Transactional
    public boolean applyOnlinePayment(Long intentId, long paidAmount, String transactionId, String provider) {
        var intentOpt = tuitionPaymentIntentRepository.findByIdForUpdate(intentId);
        if (intentOpt.isEmpty()) {
            log.warn("applyOnlinePayment: intent not found id={}", intentId);
            return false;
        }
        var intent = intentOpt.get();

        if (intent.getStatus() == TuitionPaymentIntentStatus.PAID) {
            log.info("applyOnlinePayment: intent {} đã PAID — idempotent no-op (webhook retry)", intentId);
            return true;
        }
        if (intent.getStatus() == TuitionPaymentIntentStatus.CANCELLED) {
            log.warn("applyOnlinePayment: intent {} đã CANCELLED — bỏ qua", intentId);
            return false;
        }
        // So khớp bằng ĐÚNG quy tắc quy đổi của vendor đã tạo đơn (gatewayFor đọc
        // intent.provider, không resolve lại theo center — xem javadoc gatewayFor).
        // longValueExact() cũ ném ArithmeticException với mọi số tiền có phần lẻ.
        long expectedVendorAmount = tuitionGatewayResolver.gatewayFor(intent.getProvider())
                .toVendorAmount(intent.getAmount(), intent.getCurrencyCode());
        if (expectedVendorAmount != paidAmount) {
            log.warn("applyOnlinePayment: amount mismatch intent={}, expected={} ({} {}), got={}",
                    intentId, expectedVendorAmount, intent.getAmount(), intent.getCurrencyCode(), paidAmount);
            return false;
        }

        // Phiếu thu còn DUE của đơn (nếu có) phải khoá TRƯỚC khi khoá registration — cùng thứ tự charge → registration với luồng
        // tay (confirmInvoice) và luồng phiếu thu (TuitionChargeServiceImpl). Trả bằng link riêng của đơn mà phiếu thu vẫn DUE thì
        // app phụ huynh còn hiện "khoản cần trả" cho khoản đã thu.
        var dueCharge = tuitionChargeRepository
                .findByRegistrationRequestIdAndStatusForUpdate(intent.getSourceRefId(), TuitionChargeStatus.DUE)
                .orElse(null);

        // Khoá registration TRƯỚC khi confirm — chống race với luồng tay
        // (confirmInvoice) cùng transition PAID→CONFIRMED 1 đơn (xem
        // RegistrationRequestRepository.findByIdForUpdate javadoc).
        var registration = registrationRepository.findByIdForUpdate(intent.getSourceRefId())
                .orElse(null);
        if (registration == null) {
            log.warn("applyOnlinePayment: registration {} không tồn tại (intent={})",
                    intent.getSourceRefId(), intentId);
            return false;
        }
        if (registration.getStatus() != RegistrationStatus.PAID) {
            // Đã CONFIRMED qua luồng khác (staff xác nhận tay trước) hoặc đã
            // CANCELLED — không áp lại, tránh cấp MoovPass/ghi ledger 2 lần.
            log.info("applyOnlinePayment: registration {} status={} != PAID — bỏ qua",
                    registration.getId(), registration.getStatus());
            return false;
        }

        InvoiceContent content = new InvoiceContent(intent.getAmount(), intent.getNote(), intent.getSessions(),
                intent.getInvoiceRequested(), intent.getCompanyName(), intent.getTaxCode(),
                intent.getInvoiceAddress(), intent.getInvoiceEmail(), intent.getCurrencyCode());
        Invoice invoice = applyConfirmedPayment(registration, intent.getPartnerId(), content,
                PaymentEvidence.online(provider, transactionId, intent.getGatewayPartnerId()), true);
        if (dueCharge != null) {
            dueCharge.setStatus(TuitionChargeStatus.PAID);
            dueCharge.setPaidAt(LocalDateTime.now());
            dueCharge.setInvoiceId(invoice.getId());
            tuitionChargeRepository.save(dueCharge);
            log.info("Tuition charge {} settled via the registration payment link (registration={})",
                    dueCharge.getId(), registration.getId());
        }

        // PHẢI đặt PAID SAU applyConfirmedPayment: nó huỷ mọi link PENDING của đơn, gồm cả link đang được áp này
        // (cùng một entity trong persistence context) — giá trị cuối cùng phải là PAID.
        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        intent.setPaidAt(LocalDateTime.now());
        intent.setPaidTransactionId(transactionId);
        tuitionPaymentIntentRepository.save(intent);

        log.info("applyOnlinePayment applied: intent={}, registration={}", intentId, registration.getId());
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationRequest getOwnedRequest(Integer requestId, Integer partnerId) {
        return findOwnedRequest(requestId, partnerId);
    }

    /**
     * Xem javadoc interface — Pha 2. Khoá registration TRƯỚC (lần chạm DB đầu
     * tiên tới row này trong transaction của CALLER — TuitionChargeServiceImpl
     * đã khoá xong charge TRƯỚC KHI gọi vào đây, đúng thứ tự charge→registration
     * mirror {@code confirmInvoice}).
     */
    @Override
    @Transactional
    public Optional<Invoice> confirmChargePayment(TuitionCharge charge, String provider, String transactionId,
                                                  Integer custodianNodeId) {
        return confirmChargePaymentWithEvidence(charge,
                PaymentEvidence.online(provider, transactionId, custodianNodeId), true);
    }

    /**
     * Mirror {@link #confirmChargePayment} nhưng cho luồng CHUYỂN KHOẢN TAY — staff
     * đã xem ảnh chứng từ + đối chiếu sao kê trước khi bấm xác nhận
     * ({@code ManualPaymentProofServiceImpl.confirm}), không có provider/mã giao dịch
     * cổng nào để ghi. Dùng lại {@link PaymentEvidence#manual} — cùng 2 nhánh loại
     * trừ nhau đã áp cho {@code confirmInvoice} (đăng ký cũ, staff xác nhận trực tiếp).
     */
    @Override
    @Transactional
    public Optional<Invoice> confirmChargePaymentManual(TuitionCharge charge, ManualPaymentProof proof) {
        // PH nộp ảnh = luôn là chuyển khoản (tiền mặt không có ảnh sao kê để nộp).
        // reviewedBy đã được set TRƯỚC khi dispatcher gọi tới đây (ManualPaymentProofServiceImpl.confirm).
        // L5: chủ STK đã được chốt lúc PH nộp ảnh (proof.bankOwnerPartnerId).
        return confirmChargePaymentWithEvidence(charge, PaymentEvidence.manual(
                InvoicePaymentMethod.BANK_TRANSFER, proof.getProofUrl(), proof.getBankAccountSnapshot(),
                proof.getSender(), proof.getReviewedBy(), proof.getBankOwnerPartnerId()),
                // Luồng này đã có thông báo "đã xác nhận chuyển khoản" riêng cho phụ huynh — không báo thêm lần nữa.
                false);
    }

    /**
     * Xem javadoc interface — Pha 2. Khoá registration TRƯỚC (lần chạm DB đầu
     * tiên tới row này trong transaction của CALLER — TuitionChargeServiceImpl
     * đã khoá xong charge TRƯỚC KHI gọi vào đây, đúng thứ tự charge→registration
     * mirror {@code confirmInvoice}).
     */
    @Override
    @Transactional
    public Optional<Invoice> confirmChargePaymentCredit(TuitionCharge charge, Integer actorUserId) {
        return confirmChargePaymentWithEvidence(charge,new PaymentEvidence(null,null,null,
                "TUITION_CHARGE:"+charge.getId(),InvoicePaymentMethod.TUITION_CREDIT,null,actorUserId,null,charge.getId()),true);
    }

    @Override
    @Transactional
    public Optional<Invoice> confirmChargePaymentMixed(TuitionCharge charge, Integer actorUserId, MixedCreditEvidence mixed) {
        return confirmChargePaymentWithEvidence(charge,new PaymentEvidence(null,mixed.bankSnapshot(),
                mixed.paymentProvider(),mixed.paymentReference(),mixed.method(),null,actorUserId,mixed.custodianNodeId(),
                charge.getId(),mixed.creditAmount(),mixed.requestHash()),true);
    }

    private Optional<Invoice> confirmChargePaymentWithEvidence(TuitionCharge charge, PaymentEvidence evidence,
                                                               boolean notifyParent) {
        var registration = registrationRepository.findByIdForUpdate(charge.getRegistrationRequestId()).orElse(null);
        if (registration == null) {
            log.warn("confirmChargePayment: registration {} không tồn tại (charge={})",
                    charge.getRegistrationRequestId(), charge.getId());
            return Optional.empty();
        }
        if (registration.getStatus() != RegistrationStatus.PAID) {
            // Đã CONFIRMED qua luồng khác (staff xác nhận tay trước) hoặc đã
            // CANCELLED — không áp lại, tránh cấp MoovPass/ghi ledger 2 lần.
            log.info("confirmChargePayment: registration {} status={} != PAID — bỏ qua (charge={})",
                    registration.getId(), registration.getStatus(), charge.getId());
            return Optional.empty();
        }

        if (evidence.creditChargeId()!=null
                && (!java.util.Objects.equals(registration.getStudentId(),charge.getStudentId())
                    || !java.util.Objects.equals(registration.getClassId(),charge.getClassId())
                    || !java.util.Objects.equals(registration.getPartnerId(),charge.getPartnerId()))) {
            throw new BusinessException("TUITION_CREDIT_CHARGE_MISMATCH","The charge does not match its registration.");
        }

        // TuitionCharge chưa có field VAT riêng (v1 không hỗ trợ xuất HĐ VAT
        // cho luồng tự phục vụ — xem docs/TUITION_PLAN.md schema §4).
        InvoiceContent content = new InvoiceContent(charge.getTotalAmount(), charge.getNote(), charge.getSessions(),
                false, null, null, null, null, charge.getCurrencyCode());
        Invoice invoice = applyConfirmedPayment(registration, charge.getPartnerId(), content, evidence, notifyParent);
        return Optional.of(invoice);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentIntentForParentResponse> getPendingPaymentIntentsForParent(Integer parentId) {
        var intents = tuitionPaymentIntentRepository.findPendingByParentId(parentId);
        if (intents.isEmpty()) return List.of();

        // 2-query pattern (mirror pageRequests): 1 lấy intent, 1 lấy registration
        // kèm student+class đã fetch sẵn — tránh N+1 khi lặp qua danh sách.
        var registrationIds = intents.stream()
                .map(TuitionPaymentIntent::getSourceRefId)
                .distinct()
                .toList();
        var registrationsById = registrationRepository.findWithDetailsByIdIn(registrationIds).stream()
                .collect(Collectors.toMap(RegistrationRequest::getId, Function.identity()));

        return intents.stream()
                .map(i -> {
                    var reg = registrationsById.get(i.getSourceRefId());
                    if (reg == null) return null; // registration bị xoá — bỏ qua, không đoán
                    return new PaymentIntentForParentResponse(
                            i.getId(),
                            reg.getStudentId(),
                            reg.getStudent() != null ? reg.getStudent().getFullName() : null,
                            reg.getClassEntity() != null ? reg.getClassEntity().getClassName() : null,
                            i.getAmount(),
                            i.getCheckoutUrl(),
                            i.getCreatedAt());
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    // ══════════════════════════════════════════════════════════
    //                       QUERIES
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<RegistrationRequest> getByPartner(Integer partnerId) {
        var raw = registrationRepository.findWithDetailsByPartnerId(partnerId);
        return new java.util.ArrayList<>(new java.util.LinkedHashSet<>(raw));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegistrationRequest> getByStudent(Integer studentId) {
        return registrationRepository.findByStudentId(studentId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Attendance> getSessionsByStudentId(Integer studentId) {
        return attendanceRepository.findByStudentId(studentId);
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private RegistrationRequest findOwnedRequest(Integer requestId, Integer partnerId) {
        var request = registrationRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration request not found."));
        return assertOwned(request, partnerId);
    }

    /**
     * Mirror {@link #findOwnedRequest} nhưng khoá row (PESSIMISTIC_WRITE) —
     * dùng cho các luồng transition trạng thái cần chống race (confirmInvoice,
     * xem docs/TUITION_PLAN.md §7.4). PHẢI là lần chạm DB đầu tiên tới row
     * này trong transaction gọi nó.
     */
    private RegistrationRequest findOwnedRequestForUpdate(Integer requestId, Integer partnerId) {
        var request = registrationRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration request not found."));
        return assertOwned(request, partnerId);
    }

    private RegistrationRequest assertOwned(RegistrationRequest request, Integer partnerId) {
        // WHY: Cho phép Complex Root quản lý đăng ký của các Zone con.
        boolean isOwner = partnerId.equals(request.getPartnerId());
        boolean isParentOfOwner = partnerRepository.findById(request.getPartnerId())
                .map(p -> partnerId.equals(p.getParentId()))
                .orElse(false);

        if (!isOwner && !isParentOfOwner) {
            throw new BusinessException("You are not authorized to process this request.");
        }
        return request;
    }

    /**
     * Bank accounts + student pool song o ROOT tenant (Complex/Center). Zone
     * (PARTNER) khong co bank rieng — resolve len cha (parentId) de lay dung
     * danh sach. Khop logic resolve rootTenantId cho student pool o listRegisterForm.
     */
    /** Mã số thuế theo quốc gia của đơn vị thu tiền (xem {@link com.moovpark.moovparkbackend.utils.TaxCodeValidator}). */
    private void assertTaxCode(Boolean invoiceRequested, String taxCode, Integer partnerId) {
        String country = partnerRepository.findById(partnerId)
                .map(com.moovpark.moovparkbackend.models.Partner::getCountry).orElse(null);
        com.moovpark.moovparkbackend.utils.TaxCodeValidator.assertValid(invoiceRequested, taxCode, country);
    }

    private boolean isOwnNodeOrBranch(Integer nodeId, Integer callerPartnerId) {
        return callerPartnerId.equals(nodeId) || partnerRepository.findById(nodeId)
                .map(p -> callerPartnerId.equals(p.getParentId()))
                .orElse(false);
    }

    private boolean isParentOf(Integer parentId, Student student) {
        return parentId.equals(student.getParentId())
                || guardians != null && guardians.has(parentId, student, GuardianAccessService.Right.VIEW);
    }

    private Integer resolveRootTenantId(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .map(p -> p.getParentId() != null ? p.getParentId() : partnerId)
                .orElse(partnerId);
    }

    private String uploadPaymentProof(MultipartFile proof) {
        if (proof == null || proof.isEmpty()) return null;
        com.moovpark.moovparkbackend.utils.UploadContentGuard.assertProofSize(proof);
        return fileService.saveFile(proof, "partner/ImgInvoice");
    }

    /**
     * WHY: Snapshot bank info at invoice creation time — audit trail.
     * Even if partner changes bank info later, the invoice retains the original.
     */
    private BankAccount snapshotBankInfo(Integer partnerId, Integer bankIndex) {
        if (bankIndex == null) return null;
        // Snapshot phai doc tu CUNG danh sach da hien thi cho user
        // (loadBankList(resolvePaymentBankOwnerId)) thi index moi khop — P6: zone
        // co STK rieng -> doc tu zone; chua co -> root.
        Integer bankPartnerId = bankAccountService.resolvePaymentBankOwnerId(partnerId);
        var partner = partnerRepository.findById(bankPartnerId).orElse(null);
        if (partner == null || partner.getBankAccounts() == null) return null;

        var banks = partner.getBankAccounts();
        if (bankIndex < 0 || bankIndex >= banks.size()) return null;
        return banks.get(bankIndex);
    }

    /**
     * Lõi dùng chung cho CẢ 2 luồng xác nhận thanh toán (tay + cổng online):
     * tạo Invoice CONFIRMED → transition PAID→CONFIRMED (Rich Domain) → enroll
     * StudentClass → ghi revenue ledger → issue bundled MoovPass. Atomic — fail
     * bất kỳ bước nào rollback toàn bộ, tránh state nửa vời (đã confirm nhưng
     * thiếu pass/ledger).
     */
    private Invoice applyConfirmedPayment(RegistrationRequest registration, Integer partnerId,
                                           InvoiceContent content, PaymentEvidence evidence,
                                           boolean notifyParent) {
        Invoice invoice = buildConfirmedInvoice(registration.getId(), partnerId, content, evidence);
        invoiceRepository.save(invoice);

        // Rich Domain: entity enforces PAID → CONFIRMED transition
        registration.confirmPayment();
        registrationRepository.save(registration);
        leadFunnelService.markEnrolled(registration.getLeadId());
        // Cựu học viên vào lớp lại sau một chiến dịch mời quay lại: ghi nhận để báo cáo hiệu quả chiến dịch.
        winbackService.markReturned(registration.getStudentId(), registration.getId());

        // Đơn đã thu tiền → mọi link thanh toán còn chờ của đơn (và của phiếu thu) hết nghĩa. Không huỷ thì app
        // phụ huynh vẫn hiện "khoản cần trả", và trả thêm lần nữa là tiền vào cổng mà không có hoá đơn (B3).
        // Link đang được áp (luồng online) cũng bị huỷ ở đây; caller đặt nó sang PAID NGAY SAU.
        paymentCleanup.cancelPendingIntents(registration.getId());

        enrollStudentInClass(registration);

        // Ghi REGISTRATION_FEE vao ledger — cung transaction voi confirm.
        // Neu fail (vd: Partner khong ton tai) -> rollback toan bo, tranh state
        // "da confirm + da enroll + da issue pass nhung khong co dong tien".
        revenueLedgerService.recordRegistrationRevenue(registration, invoice);

        // WHY: Auto-issue 1 session pass NGAY trong cùng transaction.
        //   - Atomic: nếu issue fail → rollback toàn bộ (invoice + confirm).
        //     Tránh state "đã confirm nhưng student không có pass vào cổng".
        //   - Idempotent: service tự guard existsByRegistrationRequestId,
        //     gọi nhiều lần (retry, replay) không sinh pass thừa.
        //   - 1 pass duy nhất, totalSessions = số buổi lớp học.
        //     Gate scanner decrement remainingSessions mỗi lần quét.
        //   - Bundled pass có issuePrice=0 → KHÔNG ghi revenue ledger ở đây
        //     (revenue đã ghi qua Invoice học phí phía trên).
        //   - sessions override: số buổi admin nhập lúc confirm (vd lớp 20, HS
        //     mua 4). Null → service tự resolve theo lớp.
        var issuedPassIds = moovPassKeyService.issueBundledForRegistration(registration, content.sessions());

        log.info("Invoice confirmed: registration={}, invoice={}, bundledPassIssued={}",
                registration.getId(), invoice.getId(), issuedPassIds.size());

        if (notifyParent) {
            notifyParent(registration, ParentNotificationI18n.Key.REG_ENROLLED_TITLE,
                    ParentNotificationI18n.Key.REG_ENROLLED_BODY);
        }
        return invoice;
    }

    private Invoice buildConfirmedInvoice(Integer registrationRequestId, Integer partnerId,
                                           InvoiceContent content, PaymentEvidence evidence) {
        // Xuất hóa đơn VAT (MVP): chỉ giữ thông tin pháp nhân khi khách yêu cầu.
        //   Nếu invoiceRequested=false/null → bỏ qua company/tax dù FE có gửi (tránh
        //   data rác khi khách bỏ tick checkbox sau khi đã nhập).
        boolean wantInvoice = Boolean.TRUE.equals(content.invoiceRequested());
        // TC-E-13: zero-amount enrolments and manual confirms without a due charge carry no currency;
        // use the same resolution as online payment so the invoice and its ledger row never stay NULL.
        String currency = content.currencyCode() == null || content.currencyCode().isBlank()
                ? resolvePaymentCurrency(registrationRequestId, partnerId) : content.currencyCode();

        return Invoice.builder()
                .registrationRequestId(registrationRequestId)
                .partnerId(partnerId)
                .amount(content.amount())
                .currencyCode(CurrencyResolver.snapshotCode(currency))
                .note(content.note())
                .status(InvoiceStatus.CONFIRMED)
                .paymentProofUrl(evidence.proofUrl())
                .paymentUploadedAt(evidence.proofUrl() != null ? LocalDateTime.now() : null)
                .confirmedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .bankInfoSnapshot(evidence.bankSnapshot())
                .custodianNodeId(evidence.custodianNodeId())
                .tuitionCreditChargeId(evidence.creditChargeId())
                .tuitionCreditAmount(evidence.creditAmount())
                .tuitionCreditPaymentHash(evidence.creditPaymentHash())
                .paymentProvider(evidence.paymentProvider())
                .paymentReference(evidence.paymentReference())
                .paymentMethod(evidence.method())
                .sender(evidence.sender())
                .confirmedBy(evidence.confirmedBy())
                .invoiceRequested(wantInvoice)
                .companyName(wantInvoice ? content.companyName() : null)
                .taxCode(wantInvoice ? content.taxCode() : null)
                .invoiceAddress(wantInvoice ? content.invoiceAddress() : null)
                .invoiceEmail(wantInvoice ? content.invoiceEmail() : null)
                .build();
    }

    /**
     * Idempotent — đã đang học lớp này thì bỏ qua (khớp hành vi .NET cũ).
     *
     * <p>Đã từng rút khỏi lớp ({@code isWithdrawn}) thì MỞ LẠI dòng cũ. Trước đây thấy dòng cũ là bỏ qua luôn →
     * phụ huynh đăng ký lại, trả tiền, nhưng học viên vẫn ngoài danh sách lớp (khoá composite (student, class)
     * nên cũng không thể chèn dòng mới).</p>
     *
     * <p>Học viên chưa ở trạng thái "đang học" (đã học xong / đã nghỉ / bảo lưu) được đặt lại thành "đang học":
     * đã trả tiền vào lớp thì không thể còn là "đã nghỉ". Quota đã kiểm lúc duyệt đơn nên ở đây không ném lỗi —
     * tiền đã nhận, từ chối lúc này chỉ tạo ra khoản tiền mồ côi.</p>
     */
    private void enrollStudentInClass(RegistrationRequest registration) {
        // EnrollmentService tạo dòng mới hoặc mở lại dòng đã rút, ghi nhật ký, và đặt học viên về "đang học".
        // false = đã đang học lớp này (idempotent) → không đụng thêm gì.
        if (!enrollmentService.enroll(registration.getStudentId(), registration.getClassId(),
                registration.getId(), null)) {
            return;
        }
        assignHomeUnitIfMissing(registration.getStudentId(), registration.getClassId());
    }

    /**
     * P4.5 (docs/ROLE_FUNCTION_MAP.md §11.7): học viên chưa có đơn vị nhà thì lấy ĐVVH của lớp
     * đầu tiên được xác nhận — chat "Nhà trường", Ma trận, đối soát đều đọc {@code branch_id}.
     * Chi nhánh / khu cho thuê → chính node đó. Khu tự vận hành → để trống (= tổ hợp, §11.3 luật
     * 5). Lớp gắn thẳng root (dữ liệu cũ) → để trống. Không ghi đè đơn vị nhà đã có: học thêm lớp
     * ở chi nhánh khác không phải là chuyển nhà.
     */
    private void assignHomeUnitIfMissing(Integer studentId, Integer classId) {
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student == null || student.getBranchId() != null) return;
        Integer nodeId = classRepository.findById(classId).map(ClassEntity::getPartnerId).orElse(null);
        Partner node = nodeId == null ? null : partnerRepository.findById(nodeId).orElse(null);
        if (node == null || node.getParentId() == null) return;
        Partner root = partnerRepository.findById(node.getParentId()).orElse(null);
        if (OperatingUnitService.isSelfOperatedZone(node, root)) return;
        student.setBranchId(node.getId());
        studentRepository.save(student);
    }

    /**
     * Báo lễ tân + chủ trường có đơn đăng ký mới. Trước đây ghi thẳng một dòng {@code notifications} tiếng Việt cứng,
     * hiện "Học sinh #12 yêu cầu vào lớp #5" (mã số, không có tên) với {@code type="registration"} — không audience
     * nào của chuông nhân viên đọc type này nên gần như không ai thấy. Đi qua {@code notifyStaffRole} thì thông báo
     * có ngôn ngữ của trung tâm, có tên thật, và thật sự tới chuông + push của nhân viên.
     */
    private void notifyStaffAboutNewRegistration(ClassEntity clazz, Student student) {
        try {
            Integer rootTenantId = resolveRootTenantId(clazz.getPartnerId());
            String subject = (student.getFullName() == null ? "" : student.getFullName())
                    + " → " + (clazz.getClassName() == null ? "" : clazz.getClassName());
            notificationService.notifyStaffRole(rootTenantId, StaffRole.RECEPTION,
                    StaffNotice.REGISTRATION_SUBMITTED, subject, "/admin/registrations");
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo đơn đăng ký mới cho nhân viên (class {}): {}",
                    clazz.getId(), ex.getMessage());
        }
    }

    private RegistrationResponse.RegistrationSummary toSummary(RegistrationRequest r, boolean hasTuitionCharge) {
        return new RegistrationResponse.RegistrationSummary(
                r.getId(),
                r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getClassId(),
                r.getClassEntity() != null ? r.getClassEntity().getClassName() : null,
                r.getClassEntity() != null ? r.getClassEntity().getNumberOfSessions() : null,
                r.getParentId(),
                r.getParent() != null ? r.getParent().getFullName() : null,
                r.getStatus(),
                r.getRequestedAt(),
                r.getPaidAt(),
                r.getConfirmedAt(),
                r.getNote(),
                hasTuitionCharge,
                r.isPaid() ? r.getHoldExpiresAt() : null,
                r.isWaitlisted() ? r.getWaitlistOfferExpiresAt() : null,
                waitlistPosition(r)
        );
    }

    /**
     * Đóng băng policy hiệu lực lúc tạo đơn. Điều khoản trên đơn không bị đổi khi head office công bố policy mới.
     * Việc ghi nhận phụ huynh đã chấp nhận chỉ diễn ra ở endpoint có checkbox/version, không suy diễn từ hành động tạo đơn.
     */
    private void snapshotAcademicTerms(RegistrationRequest request, ClassEntity clazz) {
        TermsBundle bundle = termsFor(clazz);
        request.setPolicySnapshot(bundle.policy().deepCopy());
        request.setPolicySourceIds(bundle.sourceIds().deepCopy());
        request.setTermsSnapshot(bundle.terms().deepCopy());
        request.setTermsVersion(bundle.version());
    }

    private TermsBundle termsFor(ClassEntity clazz) {
        Integer rootId = resolveRootTenantId(clazz.getPartnerId());
        Integer branchId = rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        var resolved = academicPolicyService.resolve(rootId, branchId, clazz.getCourseId());
        JsonNode effectivePolicy = resolved == null || resolved.policy() == null
                ? JsonNodeFactory.instance.objectNode() : resolved.policy();
        var sourceIds = JsonNodeFactory.instance.arrayNode();
        if (resolved != null && resolved.sourcePolicyIds() != null) resolved.sourcePolicyIds().forEach(sourceIds::add);

        ObjectNode terms = JsonNodeFactory.instance.objectNode();
        terms.put("schemaVersion", 1);
        terms.set("academicPolicy", effectivePolicy.deepCopy());
        terms.set("sourcePolicyIds", sourceIds.deepCopy());

        return new TermsBundle(effectivePolicy, sourceIds, terms, sha256(terms.toString()));
    }

    private record TermsBundle(JsonNode policy, com.fasterxml.jackson.databind.node.ArrayNode sourceIds,
                               ObjectNode terms, String version) {}

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    /**
     * Batch check cho {@link #toSummary} — 1 query cho cả trang thay vì gọi
     * {@code existsBy...} lặp theo từng dòng (ROLE-AUDIT P0-11, Đợt D).
     */
    private java.util.Set<Integer> chargedRegistrationIds(java.util.Collection<Integer> registrationRequestIds) {
        if (registrationRequestIds.isEmpty()) return java.util.Set.of();
        return new java.util.HashSet<>(tuitionChargeRepository
                .findRegistrationRequestIdsWithActiveCharge(registrationRequestIds, TuitionChargeStatus.CANCELLED));
    }

    /**
     * Gộp registration + invoice (nếu có) thành 1 detail cho modal quản lý.
     * invoice null (đơn chưa confirm) → các field thanh toán/hóa đơn = null/false.
     */
    private RegistrationResponse.RegistrationDetail toDetail(RegistrationRequest r, Invoice inv) {
        var bank = inv != null ? inv.getBankInfoSnapshot() : null;
        return new RegistrationResponse.RegistrationDetail(
                r.getId(),
                r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getClassId(),
                r.getClassEntity() != null ? r.getClassEntity().getClassName() : null,
                r.getParentId(),
                r.getParent() != null ? r.getParent().getFullName() : null,
                r.getParent() != null ? r.getParent().getPhone() : null,
                r.getStatus(),
                r.getRequestedAt(),
                r.getPaidAt(),
                r.getConfirmedAt(),
                r.getNote(),
                inv != null ? inv.getAmount() : null,
                inv != null ? inv.getNote() : null,
                inv != null ? inv.getPaymentProofUrl() : null,
                inv != null ? inv.getPaymentUploadedAt() : null,
                bank != null ? bank.bankName() : null,
                bank != null ? bank.bankAccountNumber() : null,
                bank != null ? bank.accountHolder() : null,
                inv != null && Boolean.TRUE.equals(inv.getInvoiceRequested()),
                inv != null ? inv.getCompanyName() : null,
                inv != null ? inv.getTaxCode() : null,
                inv != null ? inv.getInvoiceAddress() : null,
                inv != null ? inv.getInvoiceEmail() : null,
                waitlistPosition(r)
        );
    }

    private List<RegistrationResponse.BankInfo> loadBankList(Integer partnerId) {
        var partner = partnerRepository.findById(partnerId).orElse(null);
        if (partner == null || partner.getBankAccounts() == null) return List.of();

        var banks = partner.getBankAccounts();
        return java.util.stream.IntStream.range(0, banks.size())
                .mapToObj(i -> {
                    var b = banks.get(i);
                    return new RegistrationResponse.BankInfo(
                            i, b.bankAccountNumber(), b.bankName(),
                            b.accountHolder(), b.qrCodeUrl(), b.active());
                })
                .filter(RegistrationResponse.BankInfo::active)
                .toList();
    }
}
