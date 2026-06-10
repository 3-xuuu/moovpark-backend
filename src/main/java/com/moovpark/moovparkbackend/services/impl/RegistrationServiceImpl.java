package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.dto.response.RegistrationResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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
public class RegistrationServiceImpl implements RegistrationService {

    private final RegistrationRequestRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final ClassRepository classRepository;
    private final ParentRepository parentRepository;
    private final StudentClassRepository studentClassRepository;
    private final InvoiceRepository invoiceRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationRepository notificationRepository;
    private final AttendanceRepository attendanceRepository;
    private final FileService fileService;
    private final MoovPassKeyService moovPassKeyService;
    private final RevenueLedgerService revenueLedgerService;

    // ══════════════════════════════════════════════════════════
    //                         CRUD
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public RegistrationResponse.RegisterFormPage listRegisterForm(Integer partnerId) {
        var rawRequests = registrationRepository.findWithDetailsByPartnerId(partnerId);
        var requests = new java.util.LinkedHashSet<>(rawRequests)
                .stream().map(this::toSummary).toList();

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
                .filter(c -> c.getClosedAt() == null)
                .map(c -> new RegistrationResponse.ClassDropdown(c.getId(), c.getClassName())).toList();

        // Bank accounts (P6): zone đã được uỷ quyền + khai báo STK active riêng →
        // hiện STK của ZONE (tự thu); chưa có → fallback STK trung tâm (root).
        var bankList = loadBankList(resolvePaymentBankPartnerId(partnerId));

        return new RegistrationResponse.RegisterFormPage(requests, students, classes, bankList);
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationResponse.RegistrationSummary getRequest(Integer requestId, Integer partnerId) {
        return toSummary(findOwnedRequest(requestId, partnerId));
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
        List<RegistrationResponse.RegistrationSummary> ordered = idPage.getContent().stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .map(this::toSummary)
                .toList();
        return new PageImpl<>(ordered, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional
    public void saveRequest(com.moovpark.moovparkbackend.dto.request.RegistrationRequest req, Integer partnerId) {
        // Guard: lớp đã đóng → không nhận đăng ký mới (hết kỳ, mở lớp khác).
        var clazz = classRepository.findById(req.classId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        if (clazz.getClosedAt() != null) {
            throw new BusinessException("This class is closed and no longer accepts new registrations.");
        }

        // Guard: duplicate check
        if (registrationRepository.existsByStudentIdAndClassId(req.studentId(), req.classId())) {
            throw new BusinessException("Student already registered for this class.");
        }

        var request = RegistrationRequest.builder()
                .studentId(req.studentId())
                .classId(req.classId())
                .parentId(req.parentId())
                .partnerId(partnerId)
                .status(req.status() != null ? req.status() : RegistrationStatus.PENDING)
                .note(req.note())
                .requestedAt(LocalDateTime.now())
                .build();

        registrationRepository.save(request);
        log.info("Registration saved: student={}, class={}", req.studentId(), req.classId());
    }

    @Override
    @Transactional
    public void deleteRequest(Integer requestId, Integer partnerId) {
        var request = findOwnedRequest(requestId, partnerId);
        registrationRepository.delete(request);
    }

    // ══════════════════════════════════════════════════════════
    //                       WORKFLOW
    // ══════════════════════════════════════════════════════════

    /**
     * Parent đăng ký lớp học cho học sinh.
     * Business rules:
     *  1. Học sinh phải có status "Currently studying"
     *  2. Chưa đăng ký lớp này trước đó
     *  3. Lớp phải tồn tại
     */
    @Override
    @Transactional
    public RegistrationRequest registerClass(Integer studentId, Integer classId, Integer parentId) {
        var student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));

        if (!"Currently studying".equals(student.getStatus())) {
            throw new BusinessException("Student is not currently studying.");
        }

        var classEntity = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));

        if (classEntity.getClosedAt() != null) {
            throw new BusinessException("This class is closed and no longer accepts new registrations.");
        }

        if (registrationRepository.existsByStudentIdAndClassId(studentId, classId)) {
            throw new BusinessException("Student has already registered for this class.");
        }

        var request = RegistrationRequest.builder()
                .studentId(studentId)
                .classId(classId)
                .parentId(parentId)
                .partnerId(classEntity.getPartnerId())
                .status(RegistrationStatus.PENDING)
                .build();

        var saved = registrationRepository.save(request);
        sendNotificationToPartner(classEntity.getPartnerId(), studentId, classId);
        log.info("Registration created: student={}, class={}", studentId, classId);
        return saved;
    }

    /** Partner duyệt đơn — PENDING → PAID. State transition in entity. */
    @Override
    @Transactional
    public void approve(Integer requestId, Integer partnerId) {
        var request = findOwnedRequest(requestId, partnerId);
        request.approve(); // Rich Domain: entity enforces PENDING guard
        registrationRepository.save(request);
        log.info("Registration approved: id={}", requestId);
    }

    /** Partner từ chối — PENDING → CANCELLED. */
    @Override
    @Transactional
    public void reject(Integer requestId, Integer partnerId, String reason) {
        var request = findOwnedRequest(requestId, partnerId);
        request.reject(reason); // Rich Domain: entity enforces PENDING guard
        registrationRepository.save(request);
        log.info("Registration rejected: id={}", requestId);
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
        var request = findOwnedRequest(requestId, partnerId);
        request.cancelAfterConfirmed(reason); // Rich Domain: guard CONFIRMED
        registrationRepository.save(request);

        int revokedCount = moovPassKeyService.revokeBundledForRegistration(requestId, reason);
        markStudentWithdrawn(request.getStudentId(), request.getClassId());

        // Reversal vao ledger — ghi entry doi dau cua REGISTRATION_FEE goc.
        // Theo quyet dinh nghiep vu: cancel = ghi reversal ngay, khong cho
        // den khi accounting approve refund (giu doanh thu net = 0 ngay).
        revenueLedgerService.recordRegistrationReversal(request, reason);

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
    public void confirmInvoice(ConfirmInvoiceRequest req, MultipartFile proof, Integer partnerId) {
        var registration = findOwnedRequest(req.registrationRequestId(), partnerId);

        // Bắt buộc chọn tài khoản nhận tiền + đính kèm chứng từ chuyển khoản.
        // WHY server-side (không chỉ FE): confirmInvoice ghi doanh thu vào ledger
        // + phát hành MoovPass → phải có audit trail thanh toán đầy đủ, không cho
        // bypass qua API trực tiếp.
        if (req.bankAccountIndex() == null) {
            throw new BusinessException("Vui lòng chọn tài khoản ngân hàng nhận tiền.");
        }
        if (proof == null || proof.isEmpty()) {
            throw new BusinessException("Vui lòng đính kèm ảnh chứng từ chuyển khoản.");
        }

        String proofUrl = uploadPaymentProof(proof);
        BankAccount bankSnapshot = snapshotBankInfo(partnerId, req.bankAccountIndex());
        Invoice invoice = createConfirmedInvoice(req, partnerId, proofUrl, bankSnapshot);
        invoiceRepository.save(invoice);

        // Rich Domain: entity enforces PAID → CONFIRMED transition
        registration.confirmPayment();
        registrationRepository.save(registration);

        enrollStudentInClass(registration.getStudentId(), registration.getClassId());

        // Ghi REGISTRATION_FEE vao ledger — cung transaction voi confirmInvoice.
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
        var issuedPassIds = moovPassKeyService.issueBundledForRegistration(registration, req.sessions());

        log.info("Invoice confirmed: registration={}, invoice={}, bundledPassIssued={}",
                registration.getId(), invoice.getId(), issuedPassIds.size());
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
    private Integer resolveRootTenantId(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .map(p -> p.getParentId() != null ? p.getParentId() : partnerId)
                .orElse(partnerId);
    }

    /**
     * Resolve partner sở hữu STK phục vụ THANH TOÁN (P6 branch delegation):
     * zone đã khai báo STK active RIÊNG → zone tự thu (dùng STK zone); chưa có →
     * fallback root. KHỚP {@code BankAccountServiceImpl.listActiveForPayment} để
     * registration của zone hiện đúng STK zone (tiền về đúng cơ sở thu).
     *
     * <p>WHY dùng CHUNG cho cả loadBankList (hiển thị) lẫn snapshotBankInfo (lưu
     * invoice): bankAccountIndex client gửi là vị trí trong DANH SÁCH đã hiển thị
     * → snapshot phải đọc đúng MẢNG bank đó thì index mới khớp. Lệch resolver =
     * snapshot nhầm tài khoản.</p>
     */
    private Integer resolvePaymentBankPartnerId(Integer partnerId) {
        var caller = partnerRepository.findById(partnerId).orElse(null);
        if (caller == null) return partnerId;
        boolean hasOwnActive = caller.getBankAccounts() != null
                && caller.getBankAccounts().stream().anyMatch(BankAccount::active);
        if (hasOwnActive) return partnerId; // zone tự thu bằng STK riêng
        return caller.getParentId() != null ? caller.getParentId() : partnerId;
    }

    private String uploadPaymentProof(MultipartFile proof) {
        if (proof == null || proof.isEmpty()) return null;
        return fileService.saveFile(proof, "partner/ImgInvoice");
    }

    /**
     * WHY: Snapshot bank info at invoice creation time — audit trail.
     * Even if partner changes bank info later, the invoice retains the original.
     */
    private BankAccount snapshotBankInfo(Integer partnerId, Integer bankIndex) {
        if (bankIndex == null) return null;
        // Snapshot phai doc tu CUNG danh sach da hien thi cho user
        // (loadBankList(resolvePaymentBankPartnerId)) thi index moi khop — P6: zone
        // co STK rieng -> doc tu zone; chua co -> root.
        Integer bankPartnerId = resolvePaymentBankPartnerId(partnerId);
        var partner = partnerRepository.findById(bankPartnerId).orElse(null);
        if (partner == null || partner.getBankAccounts() == null) return null;

        var banks = partner.getBankAccounts();
        if (bankIndex < 0 || bankIndex >= banks.size()) return null;
        return banks.get(bankIndex);
    }

    private Invoice createConfirmedInvoice(ConfirmInvoiceRequest req, Integer partnerId,
                                           String proofUrl, BankAccount bankSnapshot) {
        // Xuất hóa đơn VAT (MVP): chỉ giữ thông tin pháp nhân khi khách yêu cầu.
        //   Nếu invoiceRequested=false/null → bỏ qua company/tax dù FE có gửi (tránh
        //   data rác khi khách bỏ tick checkbox sau khi đã nhập).
        boolean wantInvoice = Boolean.TRUE.equals(req.invoiceRequested());

        return Invoice.builder()
                .registrationRequestId(req.registrationRequestId())
                .partnerId(partnerId)
                .amount(req.amount())
                .note(req.note())
                .status(InvoiceStatus.CONFIRMED)
                .paymentProofUrl(proofUrl)
                .paymentUploadedAt(proofUrl != null ? LocalDateTime.now() : null)
                .confirmedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .bankInfoSnapshot(bankSnapshot)
                .invoiceRequested(wantInvoice)
                .companyName(wantInvoice ? req.companyName() : null)
                .taxCode(wantInvoice ? req.taxCode() : null)
                .invoiceAddress(wantInvoice ? req.invoiceAddress() : null)
                .invoiceEmail(wantInvoice ? req.invoiceEmail() : null)
                .build();
    }

    /**
     * WHY: Idempotent — if StudentClass already exists, skip silently.
     * This matches legacy .NET behavior.
     */
    private void enrollStudentInClass(Integer studentId, Integer classId) {
        if (studentClassRepository.existsByStudentIdAndClassId(studentId, classId)) return;

        studentClassRepository.save(StudentClass.builder()
                .studentId(studentId)
                .classId(classId)
                .registrationDate(LocalDateTime.now())
                .build());
    }

    /**
     * WHY soft-delete (isWithdrawn=true) thay vì delete row:
     * StudentClass là composite key (studentId, classId) — nếu student
     * đăng ký lại cùng lớp sau khi nghỉ, hard-delete sẽ làm mất audit
     * "đã từng học và rút lui". Soft-flag giữ lịch sử + cho phép tái đăng ký
     * (chỉ cần flip isWithdrawn=false thay vì insert mới).
     */
    private void markStudentWithdrawn(Integer studentId, Integer classId) {
        studentClassRepository.findByStudentIdAndClassId(studentId, classId).ifPresent(sc -> {
            sc.setWithdrawn(true);
            studentClassRepository.save(sc);
        });
    }

    private void sendNotificationToPartner(Integer partnerId, Integer studentId, Integer classId) {
        var notification = Notification.builder()
                .partnerId(partnerId)
                .title("Đơn đăng ký mới")
                .message("Học sinh #%d yêu cầu vào lớp #%d".formatted(studentId, classId))
                .type("registration")
                .createdAt(LocalDateTime.now())
                .build();
        notificationRepository.save(notification);
    }

    private RegistrationResponse.RegistrationSummary toSummary(RegistrationRequest r) {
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
                r.getNote()
        );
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
                inv != null ? inv.getInvoiceEmail() : null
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
