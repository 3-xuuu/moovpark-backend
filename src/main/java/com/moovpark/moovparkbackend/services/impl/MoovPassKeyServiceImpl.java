package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.TopUpSessionsRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassKeyResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassSessionAdjustment;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * MoovPassKeyService — Partner-side key management.
 * Center-awareness: CENTER sees keys of all children partners.
 * PARTNER sees only own keys.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MoovPassKeyServiceImpl implements MoovPassKeyService {

    private static final int MAX_KEY_RETRIES = 10;

    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final QRCodeService qrCodeService;
    private final CenterKeyConfigRepository keyConfigRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final RevenueLedgerService revenueLedgerService;
    private final PlanQuotaValidator quotaValidator;
    private final DelegationGuard delegationGuard;
    private final InvoiceRepository invoiceRepository;
    private final com.moovpark.moovparkbackend.services.SessionPurchasePricing sessionPurchasePricing;
    /** Đợt A: STK nhận cho top-up đọc CÙNG danh sách FE hiện (root-aware, lọc active). */
    private final BankAccountService bankAccountService;
    private final CallerContextService callerContextService;
    private final FinanceSettingsService financeSettingsService;
    private final MoovPassSessionAdjustmentRepository sessionAdjustmentRepository;
    private final com.moovpark.moovparkbackend.services.PassTypePolicy passTypePolicy;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final com.moovpark.moovparkbackend.services.RenewalCarryService renewalCarryService;
    private final com.moovpark.moovparkbackend.services.SessionPriceResolver sessionPriceResolver;

    // ──────────────────── List Keys (Center-aware) ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<KeySummary> listKeys(Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        var partner = findPartner(partnerId);
        var keys = loadKeysByCenterAwareness(partner);
        return keys.stream().map(this::toKeySummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KeySummary> searchKeys(Integer partnerId, String search, String status,
                                       String category, Pageable pageable) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        findPartner(partnerId); // validate ton tai (đồng thời la rootId cua scope)

        // Moc thoi gian tinh o Java (UTC+7) — SQL chi so sanh. shelf-life 30 ngay
        // cho Entry/Day Pass chua quet. Khop MoovPassKey.isTimeExpired().
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDateTime shelfCutoff = now.minusDays(30);

        String searchParam = (search == null || search.isBlank()) ? null : "%" + search.trim() + "%";
        String statusParam = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status))
                ? null : status.toLowerCase();

        // FE category: "1" = Entry (passCategory=1); "2"/"3" = passType (Day/Session).
        Integer passCategory = null;
        Integer passType = null;
        if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
            if ("1".equals(category)) {
                passCategory = 1;
            } else {
                try { passType = Integer.valueOf(category); } catch (NumberFormatException ignored) { /* bo qua */ }
            }
        }

        return keyRepository.searchKeys(partnerId, searchParam, statusParam, passCategory, passType,
                        now, shelfCutoff, pageable)
                .map(this::toKeySummary);
    }

    @Override
    @Transactional(readOnly = true)
    public KeyStats getKeyStats(Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        findPartner(partnerId);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        LocalDateTime shelfCutoff = now.minusDays(30);
        List<Object[]> rows = keyRepository.keyStats(partnerId, now, shelfCutoff);
        Object[] r = rows.isEmpty() ? new Object[7] : rows.get(0);
        return new KeyStats(num(r[0]), num(r[1]), num(r[2]), num(r[3]), num(r[4]), num(r[5]), num(r[6]));
    }

    /** Null-safe convert cot COUNT/SUM (BigInteger/Long) cua native query sang long. */
    private long num(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    // ──────────────────── Generate Form Data ────────────────────

    @Override
    @Transactional(readOnly = true)
    public GenerateFormData getGenerateFormData(Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        var partner = findPartner(partnerId);
        Integer centerId = partner.resolveCenterId();

        // Student pool theo caller:
        //   - ROOT (Center/Complex): toan bo pool theo rootTenantId.
        //   - ZONE con: chi HS dang enroll vao class cua zone (findEnrolledInZone)
        //     — student column partnerId da drop (V20260514), zone access qua enrollment.
        // WHY: neu zone goi findByRootTenantId(zoneId) se rong (student neo o root)
        //   -> form Session Pass khong co HS de chon. Phai branch dung nguon.
        boolean isZoneCaller = partner.getParentId() != null
                && !partner.isCenter() && !partner.isComplex();
        var students = isZoneCaller
                ? studentRepository.findEnrolledInZone(partnerId)
                : studentRepository.findByRootTenantId(partnerId);
        // parents + classes: findByPartnerId da la scope cha-con (parent) / theo
        //   partnerId truc tiep (class thuoc zone) -> dung cho ca root lan zone.
        var parents = parentRepository.findByPartnerId(partnerId);
        var classes = classRepository.findByPartnerId(partnerId);

        var users = new ArrayList<UserSelection>();
        students.forEach(s -> users.add(new UserSelection("stu-" + s.getId(), s.getFullName() + " (Student)")));
        parents.forEach(p -> users.add(new UserSelection("par-" + p.getId(), p.getFullName() + " (Parent)")));

        var classSelections = classes.stream()
                .map(c -> new ClassSelection(c.getId(), c.getClassName()))
                .toList();

        var availableTypes = resolveAvailablePassTypes(partner);
        var configs = new ArrayList<PassTypeConfig>();
        
        if (centerId != null) {
            for (int type : availableTypes) {
                keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, type)
                    .ifPresent(cfg -> {
                        Integer defQ = switch(type) {
                            case 1 -> cfg.getDefaultUsageCount();
                            case 2 -> 1; // Day pass is 1 use/day by default?
                            case 3 -> cfg.getDefaultSessions();
                            default -> 1;
                        };
                        Integer defD = switch(type) {
                            case 1 -> 1;
                            case 2 -> cfg.getDurationDays();
                            case 3 -> 180;
                            default -> 30;
                        };
                        configs.add(new PassTypeConfig(type, defQ, defD));
                    });
            }
        }

        return new GenerateFormData(users, classSelections, availableTypes, configs);
    }

    // ──────────────────── Generate Keys ────────────────────

    /**
     * Story:
     * 1. Parse userId → studentId / parentId
     * 2. Determine batch count (EntryPass = batch, ClassPass = single)
     * 3. For each key: generate unique code → generate QR → persist
     */
    @Override
    @Transactional
    public GenerateResult generateKeys(GenerateMoovPassRequest request, Integer partnerId) {
        // Delegation gate (Phase 3): root luon qua; zone con phai duoc uy quyen MANAGE_MOOVPASS.
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        // Feature gate (plan_limits): Trial khong duoc phat hanh MoovPass / The thanh vien.
        // Luong partner chu dong tao key thi NEM LOI; issueBundledForRegistration (auto tu
        // dang ky) thi BO QUA buoc cap the de khong vo critical path confirmInvoice.
        quotaValidator.assertFeatureAllowed(PlanFeature.MOOVPASS, partnerId);
        var partner = findPartner(partnerId);
        // §11.8: trụ sở CENTER không bán — thẻ phát hành ở chi nhánh (thẻ cấp kèm học phí vẫn
        //   tự sinh ở chi nhánh của lớp, không đi qua đây). Vé cổng / vé ngày chỉ cây COMPLEX.
        if (partner.isCenter()) {
            throw new BusinessException("The center headquarters does not issue passes. Issue them at a branch.");
        }
        passTypePolicy.assertAllowed(partner, request.passCategory());
        var parsed = parseUserId(request.userId());

        // WHY: Business rule — SystemAdmin phải cấu hình giá cho center trước.
        // Nếu chưa có active CenterKeyConfig cho center + passType → chặn tạo key.
        guardKeyConfigExists(partner, request.passCategory());

        guardClassPassRequirements(request, parsed);

        int count = (request.passCategory() == 1 || request.passCategory() == 2)
                ? Math.max(1, request.numberOfKeys())
                : 1;

        // Cấu hình giá giống hệt nhau cho mọi thẻ trong lô → tra 1 lần, không tra lại từng thẻ.
        var configOpt = keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(
                partner.resolveCenterId(), request.passCategory());
        var createdKeys = new ArrayList<CreatedKey>();
        for (int i = 0; i < count; i++) {
            var key = buildAndSaveKey(request, partner, parsed, configOpt);
            createdKeys.add(new CreatedKey(key.getId(), key.getKeyCode()));
        }

        log.info("Generated {} MoovPass keys for partner={}", count, partnerId);
        return new GenerateResult(count, createdKeys);
    }

    // ──────────────────── Bundled Issue (Auto from Registration) ────────────────────

    /**
     * <b>Auto-issue 1 session pass khi RegistrationRequest CONFIRMED.</b>
     * <p>
     * Story:
     *  1. Idempotent guard — đã issue rồi thì return rỗng (tránh double).
     *  2. Resolve số buổi từ {@code class_schedules.findByClassId} — đây là
     *     nguồn truth duy nhất về "lớp có bao nhiêu buổi".
     *     Fallback nếu chưa có schedule: dùng {@code defaultSessions} từ
     *     active CenterKeyConfig (session pass), cuối cùng fallback hằng số
     *     CONST_FALLBACK_SESSIONS để không bao giờ throw — bundled flow
     *     được gọi từ confirmInvoice là critical path, không được block.
     *  3. Tạo 1 pass duy nhất với totalSessions = số buổi lớp.
     *     Gate scanner decrement remainingSessions mỗi lần quét.
     *  4. Trả về list chứa ID đã tạo (1 phần tử).
     * <p>
     * <b>WHY 1 pass thay vì N pass riêng (mỗi pass 1 buổi)?</b>
     * Trực quan hơn cho user: 1 thẻ QR, quét N lần, remainingSessions giảm dần.
     * Đơn giản hóa quản lý: parent/student chỉ thấy 1 pass per class.
     */
    @Override
    @Transactional
    public List<Integer> issueBundledForRegistration(RegistrationRequest registration, Integer sessionsOverride) {
        if (registration == null || registration.getId() == null) {
            throw new BusinessException("Registration must be persisted before issuing pass.");
        }

        // 1. Idempotent guard — không re-issue cho registration đã có bundled pass.
        if (keyRepository.existsByRegistrationRequestId(registration.getId())) {
            log.info("Bundled pass already issued for registration={}, skip.", registration.getId());
            return List.of();
        }

        // Auto-issue cũng tạo entitlement mới nên vẫn theo feature gate của luồng generate
        // thủ công — nhưng BỎ QUA chứ không ném lỗi: hàm này chạy chung transaction với
        // xác nhận học phí, ném lỗi ở đây sẽ huỷ luôn cả việc xác nhận (gói Trial tắt
        // MoovPass từng không xác nhận được học phí nào). Đặt sau idempotent để retry an toàn.
        if (!quotaValidator.isFeatureAllowed(PlanFeature.MOOVPASS, registration.getPartnerId())) {
            log.info("Plan of partner={} has no MoovPass — skip bundled pass for registration={}.",
                    registration.getPartnerId(), registration.getId());
            return List.of();
        }

        // 2. Resolve session count: ưu tiên override admin nhập lúc confirm (linh
        //    hoạt theo HS), else multi-level fallback theo lớp.
        int totalSessions = (sessionsOverride != null && sessionsOverride > 0)
                ? sessionsOverride
                : resolveBundledSessionCount(registration);

        // 3. Resolve parentId — fix: khi admin tao registration tu form web,
        // co the bo trong parentId (chi chon student). App parent query theo
        // parentId, neu pass khong co parentId thi parent KHONG nhin thay the.
        // Lookup tu Student.parentId de bao dam co value.
        Integer resolvedParentId = registration.getParentId();
        if (resolvedParentId == null && registration.getStudentId() != null) {
            resolvedParentId = studentRepository.findById(registration.getStudentId())
                    .map(s -> s.getParentId())
                    .orElse(null);
            if (resolvedParentId != null) {
                log.info("Resolved parentId={} from student={} (registration had null parentId)",
                        resolvedParentId, registration.getStudentId());
            }
        }

        // 4. Issue 1 pass duy nhất với totalSessions = số buổi của lớp.
        //    WHY 1 pass thay vì N pass riêng:
        //      - Trực quan hơn cho user: 1 thẻ, quét N lần, remainingSessions giảm dần.
        //      - Gate scanner decrement remainingSessions mỗi lần scan.
        //      - Đơn giản hóa quản lý: parent/student chỉ thấy 1 pass per class.
        var registrationForPass = registration;
        if (!java.util.Objects.equals(registrationForPass.getParentId(), resolvedParentId)) {
            registrationForPass = cloneWithParentId(registration, resolvedParentId);
        }

        String keyCode = generateUniqueKeyCode();
        String qrData = qrCodeService.generateQrCode(keyCode);
        var pass = MoovPassKey.bundledForRegistration(registrationForPass, keyCode, qrData, totalSessions);
        var savedPass = keyRepository.save(pass);
        var savedId = savedPass.getId();
        sessionLedgerService.recordPurchase(savedPass, totalSessions, "REGISTRATION", registration.getId(), null);
        // Khoá mới sinh từ đề nghị tái tục + luật CARRY_TO_NEXT: buổi dư của thẻ lớp cũ chuyển sang thẻ này (L4 leftover_rule).
        renewalCarryService.carryInto(savedPass, registration);

        log.info("Issued 1 bundled session pass (totalSessions={}) for registration={}, student={}, class={}",
                totalSessions, registration.getId(), registration.getStudentId(), registration.getClassId());
        return List.of(savedId);
    }

    /**
     * <b>WHY chiến lược 4-tầng:</b>
     *  - Ưu tiên 1: {@code ClassEntity.numberOfSessions} — admin nhập lúc tạo
     *    lớp = gói khoá học đã bán. Nguồn CHÍNH: chính xác kể cả khi lớp CHƯA
     *    kịp tạo schedule (root cause của bug pass rơi vào fallback đoán mò).
     *  - Ưu tiên 2: count {@code class_schedules} — số buổi đã lên lịch thực tế
     *    (lớp cũ chưa set numberOfSessions).
     *  - Ưu tiên 3: {@code CenterKeyConfig.defaultSessions} — center policy.
     *  - Ưu tiên 4: hằng số an toàn (10) — last-resort, log warn để ops biết.
     */
    private int resolveBundledSessionCount(RegistrationRequest registration) {
        var clazz = classRepository.findById(registration.getClassId()).orElse(null);
        if (clazz != null && clazz.getNumberOfSessions() != null && clazz.getNumberOfSessions() > 0) {
            return clazz.getNumberOfSessions();
        }

        int scheduleCount = classScheduleRepository.findByClassId(registration.getClassId()).size();
        if (scheduleCount > 0) return scheduleCount;

        var partner = partnerRepository.findById(registration.getPartnerId()).orElse(null);
        Integer centerId = partner != null ? partner.resolveCenterId() : null;
        if (centerId != null) {
            var cfg = keyConfigRepository
                    .findByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 3) // 3 = Session Pass
                    .orElse(null);
            if (cfg != null && cfg.getDefaultSessions() != null && cfg.getDefaultSessions() > 0) {
                log.warn("Class={} has no schedules; using CenterKeyConfig.defaultSessions={}",
                        registration.getClassId(), cfg.getDefaultSessions());
                return cfg.getDefaultSessions();
            }
        }

        log.warn("Class={} has no schedules and no active CenterKeyConfig; fallback to default {} sessions.",
                registration.getClassId(), CONST_FALLBACK_SESSIONS);
        return CONST_FALLBACK_SESSIONS;
    }

    private static final int CONST_FALLBACK_SESSIONS = 10;

    /**
     * WHY clone thay vi setter tren registration goc: tranh Hibernate dirty
     * check + flush ngoai y muon (registration vua duoc confirmPayment().save()
     * o RegistrationServiceImpl). Day chi la "carrier" cho factory, khong
     * persist registration object nay.
     */
    private RegistrationRequest cloneWithParentId(RegistrationRequest src, Integer parentId) {
        return RegistrationRequest.builder()
                .id(src.getId())
                .studentId(src.getStudentId())
                .classId(src.getClassId())
                .parentId(parentId)
                .partnerId(src.getPartnerId())
                .requestedAt(src.getRequestedAt())
                .status(src.getStatus())
                .build();
    }

    /**
     * Bulk revoke bundled pass của 1 registration.
     * <p>
     * Story:
     *  1. Load all bundled pass theo registrationRequestId.
     *  2. Bỏ qua pass đã revoke. Pass đã scan VẪN bị khoá (lịch sử quét giữ nguyên).
     *  3. Gọi {@code revoke()} trên từng pass.
     *  4. Save batch.
     */
    @Override
    @Transactional
    public int revokeBundledForRegistration(Integer registrationRequestId, String reason) {
        var allBundled = keyRepository.findByRegistrationRequestId(registrationRequestId);
        if (allBundled.isEmpty()) {
            log.info("No bundled pass found for registration={}, skip revoke.", registrationRequestId);
            return 0;
        }

        // WHY filter ở Java thay vì JPQL: list size nhỏ, filter in-memory đơn giản.
        // Thẻ đã quét cũng bị khoá: mỗi đơn chỉ có 1 thẻ nhiều buổi, bỏ qua thẻ đã quét
        // nghĩa là huỷ đơn không khoá được gì. Lịch sử quét vẫn giữ nguyên.
        var toRevoke = allBundled.stream()
                .filter(p -> !p.isRevoked())
                .toList();

        for (var pass : toRevoke) {
            pass.revoke(reason);
        }
        keyRepository.saveAll(toRevoke);

        log.info("Revoked {}/{} bundled passes for registration={} (reason={})",
                toRevoke.size(), allBundled.size(), registrationRequestId, reason);
        return toRevoke.size();
    }

    // ──────────────────── Top-up Sessions ────────────────────

    /**
     * Nạp thêm buổi vào thẻ Session Pass hiện có — cộng vào thẻ cũ (1 QR), không
     * phát hành thẻ mới. Cho phép "sống lại" thẻ đã xài hết. Ghi doanh thu nếu
     * có {@code amount}.
     * <p>
     * <b>WHY chỉ Session Pass (passType=3):</b> Entry/Day pass không có khái niệm
     * "số buổi" để cộng. Top-up chỉ ý nghĩa với thẻ theo buổi.
     */
    @Override
    @Transactional
    public void topUpSessions(Integer keyId, TopUpSessionsRequest request, Integer partnerId, User caller) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        quotaValidator.assertFeatureAllowed(PlanFeature.MOOVPASS, partnerId);
        var key = keyRepository.findByIdForUpdate(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("Key not found."));

        // Authz center-aware: caller phải sở hữu thẻ HOẶC là Complex cha của
        // partner sở hữu (giống findOwnedRequest ở RegistrationService).
        boolean owned = key.getPartnerId() != null && (
                key.getPartnerId().equals(partnerId)
                || partnerRepository.findById(key.getPartnerId())
                        .map(p -> partnerId.equals(p.getParentId())).orElse(false));
        if (!owned) {
            throw new BusinessException("You are not authorized to modify this key.");
        }

        if (key.getPassType() != 3) {
            throw new BusinessException("Only Session Passes can be topped up with sessions.");
        }

        boolean paidTopUp = request.amount() != null && request.amount().signum() > 0;
        if (request.amount() != null && request.amount().signum() < 0) {
            throw new BusinessException("Top-up amount cannot be negative.");
        }
        validateTopUpInvoiceRequest(request, paidTopUp);

        Integer staffUserId = caller.getId();
        // ROLE-AUDIT P0-10/P0-11 (Đợt D, 22/09/2026): chủ trường (root owner) không giới
        // hạn — chỉ nhân viên (staff tại root hoặc zone được uỷ quyền) bị áp trần. Không
        // dùng ctx.isOwner() cho zone owner (PARTNER type) — họ vẫn được coi là "chủ" của
        // chi nhánh mình, chỉ nhân viên (RECEPTION/ACCOUNTANT/...) mới bị chặn.
        boolean isStaffCaller = !callerContextService.resolve(caller).isOwner();
        if (isStaffCaller) {
            if (!paidTopUp) {
                assertFreeSessionsWithinCap(request, partnerId);
            } else {
                assertPaidTopUpWithinDiscountCap(key, request, partnerId);
            }
        }

        // Đợt A: có thu tiền → phải nói tiền vào đâu. BANK_TRANSFER + trung tâm có STK
        // → bắt buộc chọn; CASH không cần. Online không đi qua endpoint staff này.
        InvoicePaymentMethod method = paidTopUp ? request.effectiveMethod() : null;
        com.moovpark.moovparkbackend.models.BankAccount bankSnapshot = null;
        if (paidTopUp) {
            if (!method.isManual()) {
                throw new BusinessException("Payment method " + method + " can only be recorded through the payment gateway.");
            }
            if (method == InvoicePaymentMethod.BANK_TRANSFER) {
                var banks = bankAccountService.listActiveForPayment(key.getPartnerId());
                if (!banks.isEmpty() && request.bankAccountIndex() == null) {
                    throw new BusinessException("Please select the receiving bank account.");
                }
                bankSnapshot = resolveBankSnapshot(banks, request.bankAccountIndex());
            }
        }

        String purchaseCurrency = sessionPurchasePricing.currencyOf(key);
        key.addSessions(request.additionalSessions());
        keyRepository.save(key);
        sessionLedgerService.recordPurchase(key, request.additionalSessions(),
                paidTopUp ? "TOPUP_STAFF_PAID" : "TOPUP_STAFF_FREE", key.getId(), staffUserId,
                paidTopUp ? request.amount() : BigDecimal.ZERO, purchaseCurrency);

        // Mỗi top-up có thu tiền luôn sinh cả ledger và invoice giao dịch. Checkbox
        // invoiceRequested chỉ điều khiển quy trình xuất VAT.
        if (paidTopUp) {
            String fullNote = buildTopUpNote(key, request.note(), bankSnapshot, method);
            // L5: cùng node đã liệt kê STK ở trên (key.partnerId).
            Integer custodianNodeId = bankAccountService.resolveManualCustodianId(key.getPartnerId(), method);
            revenueLedgerService.recordMoovPassTopUp(key, request.amount(), fullNote, custodianNodeId, purchaseCurrency);
            createTopUpInvoice(key, request, method, bankSnapshot, staffUserId, custodianNodeId, purchaseCurrency);
        } else {
            // ROLE-AUDIT P0-10: ghi lịch sử MỌI lần nạp miễn phí (kể cả chủ trường —
            // không giới hạn nhưng vẫn cần biết ai/khi nào/bao nhiêu/vì sao).
            sessionAdjustmentRepository.save(MoovPassSessionAdjustment.builder()
                    .moovPassKeyId(key.getId())
                    .partnerId(partnerId)
                    .additionalSessions(request.additionalSessions())
                    .reason(request.note() == null ? "" : request.note())
                    .grantedByUserId(staffUserId)
                    .build());
        }

        log.info("Topped up {} sessions for key={} (total={}, remaining={}), amount={}, bankIndex={}, invoice={}",
                request.additionalSessions(), key.getId(), key.getTotalSessions(), key.getRemainingSessions(),
                request.amount(), request.bankAccountIndex(), request.invoiceRequested());
    }

    /**
     * ROLE-AUDIT P0-10: nhân viên nạp buổi MIỄN PHÍ tối đa
     * {@link FinanceSettings#effectiveMaxFreeSessionsPerStaff()} buổi/lần, BẮT BUỘC lý
     * do (tái dùng {@code request.note()} làm lý do — request này vốn không có field
     * "lý do" riêng, note đã đúng vai trò đó cho nhánh miễn phí).
     */
    private void assertFreeSessionsWithinCap(TopUpSessionsRequest request, Integer partnerId) {
        if (request.note() == null || request.note().isBlank()) {
            throw new BusinessException("Please enter a reason when adding free sessions.");
        }
        int cap = financeSettingsService.getForTree(partnerId).effectiveMaxFreeSessionsPerStaff();
        if (request.additionalSessions() > cap) {
            throw new ForbiddenException(
                    ("Staff can add at most %d free sessions at a time. Larger amounts require the school owner.")
                            .formatted(cap));
        }
    }

    /**
     * ROLE-AUDIT P0-11 (phát hiện phụ trong lúc làm P0-10, cùng endpoint): nạp CÓ thu
     * tiền nhưng {@code amount} thấp hơn giá niêm yết (số buổi × pricePerSession) quá
     * {@link FinanceSettings#effectiveMaxDiscountPercentForStaff()}% — về bản chất là
     * giảm giá không giới hạn, phải cùng trần với 2 đường discount đã biết. Không có
     * giá niêm yết (center chưa cấu hình {@code CenterKeyConfig}) → không áp trần được,
     * bỏ qua an toàn (không chặn nhầm khi thiếu dữ liệu).
     */
    private void assertPaidTopUpWithinDiscountCap(MoovPassKey key, TopUpSessionsRequest request, Integer partnerId) {
        if (key.getPartnerId() == null) return;
        Integer centerId = partnerRepository.findById(key.getPartnerId())
                .map(Partner::resolveCenterId)
                .orElse(null);
        if (centerId == null) return;
        var cfg = keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 3).orElse(null);
        if (cfg == null || cfg.getPricePerSession() == null || cfg.getPricePerSession().signum() <= 0) return;

        // A3-02: giá niêm yết theo gói học phí của lớp, cùng nguồn với báo giá của phụ huynh.
        BigDecimal baseAmount = sessionPriceResolver.unitPriceFor(key, cfg.getPricePerSession())
                .multiply(BigDecimal.valueOf(request.additionalSessions()));
        BigDecimal discount = baseAmount.subtract(request.amount());
        if (discount.signum() <= 0) return; // amount >= giá niêm yết — không phải giảm giá.

        if (request.note() == null || request.note().isBlank()) {
            throw new BusinessException("Please enter a reason when applying a discount.");
        }
        int maxPercent = financeSettingsService.getForTree(partnerId).effectiveMaxDiscountPercentForStaff();
        BigDecimal maxDiscount = baseAmount.multiply(BigDecimal.valueOf(maxPercent))
                .divide(BigDecimal.valueOf(100), java.math.RoundingMode.HALF_UP);
        if (discount.compareTo(maxDiscount) > 0) {
            throw new ForbiddenException(
                    ("Staff can discount at most %d%% of the list price. Larger discounts require the school owner.")
                            .formatted(maxPercent));
        }
    }

    /**
     * Tạo Invoice record cho top-up MoovPass — mirror createConfirmedInvoice()
     * ở RegistrationServiceImpl nhưng gắn moovPassKeyId thay vì registrationRequestId.
     */
    private void createTopUpInvoice(MoovPassKey key, TopUpSessionsRequest request, InvoicePaymentMethod method,
                                    com.moovpark.moovparkbackend.models.BankAccount bankSnapshot, Integer staffUserId,
                                    Integer custodianNodeId, String purchaseCurrency) {
        boolean wantVatInvoice = Boolean.TRUE.equals(request.invoiceRequested());
        var invoice = Invoice.builder()
                .moovPassKeyId(key.getId())
                .partnerId(key.getPartnerId())
                .amount(request.amount())
                .currencyCode(CurrencyResolver.snapshotCode(purchaseCurrency))
                .note(request.note())
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(java.time.LocalDateTime.now())
                .createdAt(java.time.LocalDateTime.now())
                .bankInfoSnapshot(bankSnapshot)
                .custodianNodeId(custodianNodeId)
                .paymentMethod(method)
                .sender(PaymentSenderInfo.of(request.senderName(), request.senderBank(),
                        request.senderAccountLast4(), request.transferredAt(), request.transferRef()))
                .confirmedBy(staffUserId)
                .invoiceRequested(wantVatInvoice)
                .companyName(wantVatInvoice ? request.companyName().trim() : null)
                .taxCode(wantVatInvoice ? request.taxCode().trim() : null)
                .invoiceAddress(wantVatInvoice && request.invoiceAddress() != null
                        ? request.invoiceAddress().trim() : null)
                .invoiceEmail(wantVatInvoice ? request.invoiceEmail().trim() : null)
                .build();
        invoiceRepository.save(invoice);
    }

    private void validateTopUpInvoiceRequest(TopUpSessionsRequest request, boolean paidTopUp) {
        if (!Boolean.TRUE.equals(request.invoiceRequested())) return;
        if (!paidTopUp) {
            throw new BusinessException("An amount greater than 0 is required when requesting a VAT invoice.");
        }
        if (isBlank(request.companyName()) || isBlank(request.taxCode()) || isBlank(request.invoiceEmail())) {
            throw new BusinessException("Company name, tax ID and invoice email are required.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Snapshot STK nhận từ CÙNG danh sách FE đã hiện (BankAccountService.listActiveForPayment —
     * root-aware, lọc active). Match theo field {@code index} (vị trí trong mảng GỐC), KHÔNG
     * theo vị trí list đã lọc — xem gotcha ở ManualPaymentProofServiceImpl.snapshotBankAccount.
     * Trước đợt A helper này đọc thẳng bankAccounts của ROOT theo vị trí thô → lệch với
     * dropdown khi zone tự khai STK (delegation P6).
     */
    private com.moovpark.moovparkbackend.models.BankAccount resolveBankSnapshot(
            java.util.List<com.moovpark.moovparkbackend.dto.response.BankAccountResponses.BankAccountDetail> banks,
            Integer bankAccountIndex) {
        if (bankAccountIndex == null || banks == null || banks.isEmpty()) return null;
        var d = banks.stream()
                .filter(b -> b.index() == bankAccountIndex)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Invalid bank account number."));
        return new com.moovpark.moovparkbackend.models.BankAccount(d.bankAccountNumber(), d.bankName(),
                d.accountHolder(), d.qrCodeUrl(), d.active(), d.bankBin(), d.id());
    }

    /**
     * Ghép note top-up + STK nhận / phương thức. Ledger không có cột bank nên nhúng vào note.
     */
    private String buildTopUpNote(MoovPassKey key, String note,
                                  com.moovpark.moovparkbackend.models.BankAccount bank, InvoicePaymentMethod method) {
        StringBuilder sb = new StringBuilder(note != null && !note.isBlank() ? note : "MoovPass session top-up");
        if (bank != null) {
            sb.append(" · Bank: ").append(bank.bankName()).append(" - ").append(bank.bankAccountNumber());
        } else if (method == InvoicePaymentMethod.CASH) {
            sb.append(" · Cash");
        }
        return sb.toString();
    }

    // ──────────────────── Print ────────────────────

    @Override
    @Transactional(readOnly = true)
    public PrintKeyData getPrintKey(Integer keyId, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        var key = keyRepository.findById(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("Key not found."));
        assertKeyInCallerScope(key, partnerId);
        return toPrintKeyData(key);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrintKeyData> getPrintKeys(List<Integer> keyIds, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_MOOVPASS);
        var keys = keyRepository.findByIdIn(keyIds);
        keys.forEach(key -> assertKeyInCallerScope(key, partnerId));
        return keys.stream()
                .map(this::toPrintKeyData)
                .toList();
    }

    private void assertKeyInCallerScope(MoovPassKey key, Integer partnerId) {
        boolean owned = key.getPartnerId() != null && (
                key.getPartnerId().equals(partnerId)
                || partnerRepository.findById(key.getPartnerId())
                        .map(p -> partnerId.equals(p.getParentId())).orElse(false));
        if (!owned) {
            throw new ForbiddenException("You do not have permission to print this MoovPass key.");
        }
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
    }

    /**
     * WHY: Center-awareness — CENTER sees keys of all children + self.
     * PARTNER sees only own keys.
     */
    private List<MoovPassKey> loadKeysByCenterAwareness(Partner partner) {
        // WHY: Sử dụng findWithDetailsByPartnerId đã được cập nhật logic Cha-Con
        return keyRepository.findWithDetailsByPartnerId(partner.getId());
    }

    private record ParsedUserId(Integer studentId, Integer parentId) {}

    private ParsedUserId parseUserId(String userId) {
        if (userId == null || userId.isBlank()) return new ParsedUserId(null, null);

        String[] parts = userId.split("-");
        if (parts.length != 2) throw new BusinessException("Invalid user ID format.");

        int actualId = Integer.parseInt(parts[1]);
        return switch (parts[0]) {
            case "stu" -> new ParsedUserId(actualId, null);
            case "par" -> new ParsedUserId(null, actualId);
            default -> throw new BusinessException("Invalid user ID prefix: " + parts[0]);
        };
    }

    private void guardClassPassRequirements(GenerateMoovPassRequest request, ParsedUserId parsed) {
        if (request.passCategory() == 3) { // Only Session Pass requires specific assignment
            if (parsed.studentId() == null && parsed.parentId() == null) {
                throw new BusinessException("Session Pass requires selecting a student or parent.");
            }
            if (request.classId() == null) {
                throw new BusinessException("Session Pass requires selecting a class.");
            }
        }
    }

    /**
     * WHY: Chặn tạo key nếu SystemAdmin chưa cấu hình giá cho center.
     * Logic: partner.resolveCenterId() → tìm CENTER id → check active config.
     * passCategory 1 (Entry) → passType 1. passCategory 2 (Class) → passType 2 hoặc 3.
     */
    private void guardKeyConfigExists(Partner partner, int requestedType) {
        Integer centerId = partner.resolveCenterId();
        if (centerId == null) {
            throw new BusinessException(
                    "Cannot generate key: Partner is not associated with any Center or Complex. "
                    + "Please contact System Admin.");
        }

        boolean hasConfig = keyConfigRepository
                .existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, requestedType);

        if (!hasConfig) {
            String passTypeName = switch (requestedType) {
                case 1 -> "Entry Pass";
                case 2 -> "Day Pass";
                case 3 -> "Session Pass";
                default -> "Unknown Pass";
            };
            throw new BusinessException(
                    "Cannot generate " + passTypeName + " key: System Admin has not configured "
                    + "pricing for this ecosystem yet. Please contact your administrator.");
        }
    }

    /**
     * WHY: Trả về danh sách pass types đã được cấu hình giá cho center này.
     * Frontend dùng để disable/hide pass type chưa có config.
     */
    private List<Integer> resolveAvailablePassTypes(Partner partner) {
        Integer centerId = partner.resolveCenterId();
        if (centerId == null) return List.of();

        var available = new ArrayList<Integer>();
        for (int passType = 1; passType <= 3; passType++) {
            // §11.8: cây CENTER chỉ thấy thẻ buổi học dù dữ liệu cũ còn cấu hình vé cổng/vé ngày.
            if (passTypePolicy.allows(partner, passType)
                    && keyConfigRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, passType)) {
                available.add(passType); // 1 Entry · 2 Day · 3 Session
            }
        }
        return available;
    }

    private MoovPassKey buildAndSaveKey(GenerateMoovPassRequest request, Partner partner, ParsedUserId parsed,
                                        java.util.Optional<com.moovpark.moovparkbackend.models.CenterKeyConfig> configOpt) {
        String keyCode = generateUniqueKeyCode();
        String qrData = qrCodeService.generateQrCode(keyCode);

        int technicalPassType = request.passCategory();
        int dbPassCategory = (technicalPassType == 1) ? 1 : 2;

        // WHY: Business rule:
        //  • Entry (1)   → 1 lượt quét duy nhất, shelf-life 30 ngày (handle ở MoovPassKey.isTimeExpired).
        //                   Không cần usage window → duration = 0.
        //  • Day (2)     → quét không giới hạn trong 24h kể từ firstScan, shelf-life 30 ngày.
        //                   sessions giữ = 1 để DTO hiển thị, không decrement khi check-in.
        //  • Session (3) → admin nhập đúng số buổi khóa học, không shelf-life, không window.
        int duration;
        int sessions;
        switch (technicalPassType) {
            case 1 -> {
                duration = 0;
                sessions = 1;
            }
            case 2 -> {
                duration = configOpt.map(c -> c.getDurationDays() != null ? c.getDurationDays() : 1).orElse(1);
                sessions = 1;
            }
            case 3 -> {
                duration = 0;
                sessions = request.quantity() > 0
                        ? request.quantity()
                        : configOpt.map(c -> c.getDefaultSessions() != null ? c.getDefaultSessions() : 10).orElse(10);
            }
            default -> throw new BusinessException("Unsupported pass type: " + technicalPassType);
        }

        // WHY snapshot issuePrice tu CenterKeyConfig vao moi pass:
        // Bao cao doanh thu sau nay query thang tu moov_pass_keys.issue_price
        // — khong join CenterKeyConfig (config co the da dong version, ko reliable).
        // Cong thuc tinh tuy pass type, vd Entry Pass: total = price * usageCount.
        // Hien tai simplify = config.price * sessions (xap xi dung cho ca 3 loai).
        java.math.BigDecimal unitPrice = configOpt
                .map(c -> c.getPrice() != null ? c.getPrice() : java.math.BigDecimal.ZERO)
                .orElse(java.math.BigDecimal.ZERO);
        java.math.BigDecimal issuePrice;
        if (technicalPassType == 3) {
            // Session Pass: config.price is already the TOTAL for defaultSessions (admin sets pricePerSession x
            // defaultSessions). Multiplying by sessions again over-charged by a factor of the session count.
            // Pro-rate when the issued quantity differs from the configured bundle.
            int bundle = configOpt.map(c -> c.getDefaultSessions() != null ? c.getDefaultSessions() : 0).orElse(0);
            issuePrice = bundle > 0 && sessions != bundle
                    ? unitPrice.multiply(java.math.BigDecimal.valueOf(sessions))
                            .divide(java.math.BigDecimal.valueOf(bundle), 2, java.math.RoundingMode.HALF_UP)
                    : unitPrice;
        } else {
            issuePrice = unitPrice.multiply(java.math.BigDecimal.valueOf(Math.max(1, sessions)));
        }
        String issueCurrency = configOpt.map(c -> CurrencyResolver.snapshotCode(c.getCurrencyCode())).orElse(null);
        boolean validCurrency = issueCurrency != null && issueCurrency.matches("[A-Z]{3}");
        if (issuePrice.signum() > 0 && !validCurrency) {
            throw new BusinessException("STANDALONE_CURRENCY_REQUIRED",
                    "A paid standalone pass needs the currency of its issue-price configuration.");
        }
        // A free pass carries no money, so a blank or malformed configured currency is stored as unknown.
        if (!validCurrency) issueCurrency = null;

        // FIX: Resolve parentId tu Student khi admin chon "student" trong form generate.
        // App parent query theo parentId, neu pass khong co parentId → parent app
        // KHONG nhin thay the. Cung logic voi bundled flow.
        Integer resolvedParentId = parsed.parentId();
        if (resolvedParentId == null && parsed.studentId() != null) {
            resolvedParentId = studentRepository.findById(parsed.studentId())
                    .map(s -> s.getParentId())
                    .orElse(null);
            if (resolvedParentId != null) {
                log.info("Resolved parentId={} from student={} for standalone pass generation",
                        resolvedParentId, parsed.studentId());
            }
        }

        // Free-text child/parent name chỉ set khi KHÔNG có FK student (Entry/Day walk-in).
        String childName = (parsed.studentId() == null && request.childName() != null && !request.childName().isBlank())
                ? request.childName().trim() : null;
        String parentNameSnapshot = (resolvedParentId == null && request.parentName() != null && !request.parentName().isBlank())
                ? request.parentName().trim() : null;

        var key = MoovPassKey.builder()
                .partnerId(partner.getId())
                .classId(dbPassCategory == 2 ? request.classId() : null)
                .studentId(parsed.studentId())
                .parentId(resolvedParentId)
                .childName(childName)
                .parentNameSnapshot(parentNameSnapshot)
                .passCategory(dbPassCategory)
                .passType(technicalPassType)
                .durationDays(duration)
                .totalSessions(sessions)
                .remainingSessions(sessions)
                .keyCode(keyCode)
                .qrCodeData(qrData)
                .generatedAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7))
                .issuePrice(issuePrice) // source mac dinh = STANDALONE_PURCHASE
                .issueCurrencyCode(issueCurrency)
                .build();

        var saved = keyRepository.save(key);
        sessionLedgerService.recordPurchase(saved, sessions, "STANDALONE", saved.getId(), null,
                issuePrice, issueCurrency);

        // Ghi ledger ngay trong cung transaction — atomic voi key creation.
        // Service tu chan recordnay neu pass khong co revenue (issuePrice <= 0).
        revenueLedgerService.recordMoovPassStandaloneRevenue(saved);

        return saved;
    }

    /**
     * WHY: 10-char unique key with retry — matches legacy .NET GenerateUniqueKeyAsync().
     * UUID "N" format → first 10 chars. Retry up to MAX_KEY_RETRIES to avoid collision.
     */
    private String generateUniqueKeyCode() {
        for (int i = 0; i < MAX_KEY_RETRIES; i++) {
            String candidate = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
            if (!keyRepository.existsByKeyCode(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException("Failed to generate a unique key after %d retries.".formatted(MAX_KEY_RETRIES));
    }

    private KeySummary toKeySummary(MoovPassKey k) {
        return new KeySummary(
                k.getId(),
                k.getParentId(),
                k.getStudentId(),
                k.getPartner() != null ? k.getPartner().resolveCenterId() : null,
                k.getClassId(),
                null, // partnerMoovPassId is merged into partnerId
                k.getPartnerId(),
                k.getKeyCode(),
                k.getGeneratedAt(),
                k.getFirstScanAt(),
                k.computeStatus(),
                k.getLastScannedStaffName(),
                k.getPassCategory(),
                k.getPassType(),
                k.getTotalSessions(),
                k.getRemainingSessions(),
                k.getStudent() != null ? k.getStudent().getFullName() : k.getChildName(),
                k.getParent() != null ? k.getParent().getFullName() : k.getParentNameSnapshot(),
                k.getClassEntity() != null ? k.getClassEntity().getClassName() : null
        );
    }

    private PrintKeyData toPrintKeyData(MoovPassKey k) {
        return new PrintKeyData(
                k.getId(),
                k.getKeyCode(),
                k.getQrCodeData(),
                k.getGeneratedAt(),
                k.getPassCategory(),
                k.getPassType(),
                k.getTotalSessions(),
                k.getRemainingSessions(),
                k.getDurationDays(),
                k.getStudent() != null ? k.getStudent().getFullName() : k.getChildName(),
                k.getParent() != null ? k.getParent().getFullName() : k.getParentNameSnapshot(),
                k.getClassEntity() != null ? k.getClassEntity().getClassName() : null,
                k.getPartner() != null ? k.getPartner().getName() : null
        );
    }
}
