package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.TuitionChargeForParentResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPlanRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.TuitionChargeService;
import com.moovpark.moovparkbackend.services.TuitionCreditHoldService;
import com.moovpark.moovparkbackend.services.payment.ManualPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;

/**
 * TuitionChargeServiceImpl — Pha 2 (docs/TUITION_PLAN.md). Sinh charge từ
 * TuitionPlan lúc staff duyệt đăng ký + để phụ huynh tự khởi tạo thanh toán.
 * {@code implements TuitionPaymentApplier} — 1 method
 * {@code @Transactional applyOnlinePayment} thoả cả 2 interface, mirror
 * {@code GuestOrderServiceImpl}/{@code RegistrationServiceImpl} (tránh bẫy
 * Spring self-invocation làm mất {@code @Transactional}).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TuitionChargeServiceImpl implements TuitionChargeService, TuitionPaymentApplier,
        ManualPaymentApplier {

    private final TuitionChargeRepository tuitionChargeRepository;
    private final TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private final TuitionPlanRepository tuitionPlanRepository;
    private final ClassTuitionPlanRepository classTuitionPlanRepository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final RegistrationService registrationService;
    private final TuitionPaymentGatewayResolver tuitionGatewayResolver;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final CallerContextService callerContextService;
    private final FinanceSettingsService financeSettingsService;
    private final RenewalOfferRepository renewalOfferRepository;
    private final com.moovpark.moovparkbackend.services.TenantClock clock;
    private final com.moovpark.moovparkbackend.services.CohortProration cohortProration;
    private final TuitionCreditHoldService tuitionCreditHolds;
    private final PlatformTransactionManager transactions;

    /** Người giám hộ phụ (A9-02); null trong unit test dựng tay. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.moovpark.moovparkbackend.services.GuardianAccessService guardians;

    @Value("${app.payos-tuition.return-url}")
    private String payOsReturnUrl;

    @Value("${app.payos-tuition.cancel-url}")
    private String payOsCancelUrl;

    /**
     * TTL vận hành cho dedupe — xem {@code TuitionPaymentIntent.expiresAt}
     * javadoc cho lý do KHÔNG phải hạn thật của vendor.
     */
    @Value("${app.tuition-payment.intent-ttl-minutes:30}")
    private int intentTtlMinutes;

    @Override
    @Transactional
    public TuitionCharge generateForRegistration(Integer registrationRequestId, Integer partnerId,
                                                 Integer tuitionPlanId, BigDecimal discountAmount,
                                                 String discountReason, User caller) {
        RegistrationRequest registration = registrationService.getOwnedRequest(registrationRequestId, partnerId);
        if (registration.getStatus() != RegistrationStatus.PAID) {
            throw new BusinessException("Charges can only be generated for approved (PAID) orders.");
        }
        if (tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(
                registrationRequestId, TuitionChargeStatus.CANCELLED)) {
            throw new BusinessException("This order already has a tuition charge — not creating a duplicate.");
        }

        // Gói của đơn vị giữ đơn, hoặc của chính người gọi (chủ trung tâm thu cho lớp chi nhánh bằng gói cấp chuỗi).
        TuitionPlan plan = tuitionPlanRepository.findById(tuitionPlanId)
                .filter(p -> p.getPartnerId().equals(registration.getPartnerId()) || p.getPartnerId().equals(partnerId))
                .orElseThrow(() -> new BusinessException("Invalid tuition plan for this order."));

        ClassEntity classEntity = classRepository.findById(registration.getClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: #" + registration.getClassId()));

        BigDecimal override = classTuitionPlanRepository
                .findByClassIdAndTuitionPlanId(classEntity.getId(), tuitionPlanId)
                .map(ClassTuitionPlan::getPriceOverride)
                .orElse(null);
        BigDecimal baseAmount = override != null ? override : plan.resolveAmount(classEntity.getNumberOfSessions());
        if (baseAmount == null) {
            throw new BusinessException("The tuition plan is missing information to calculate the amount (number of sessions is missing).");
        }

        // A2-02: vào giữa khoá COHORT thì thu theo buổi còn lại và phát đúng số buổi còn lại; chụp ghi chú để phụ huynh
        // và kế toán thấy vì sao khác giá gói.
        Integer sessions = plan.getSessions() != null ? plan.getSessions() : classEntity.getNumberOfSessions();
        String note = null;
        var prorated = cohortProration.prorate(classEntity, registration.getPartnerId(), baseAmount, sessions,
                plan.getCurrencyCode());
        if (prorated != null) {
            baseAmount = prorated.baseAmount();
            sessions = prorated.sessions();
            note = "Prorated: %d of %d sessions remaining at enrolment.".formatted(prorated.sessions(), prorated.packageSessions());
        }

        BigDecimal discount = (discountAmount != null && discountAmount.signum() > 0)
                ? discountAmount : BigDecimal.ZERO;
        if (discount.signum() > 0 && !callerContextService.resolve(caller).isOwner()) {
            assertDiscountWithinStaffCap(baseAmount, discount, discountReason, partnerId);
        }
        // Ưu đãi đăng ký sớm của đề nghị tái tục do hệ thống áp theo số phần trăm đã chụp lúc phụ huynh nhận đề nghị; không tính
        // vào trần giảm giá của nhân viên (nhân viên không tự cho ưu đãi này).
        String reason = discountReason;
        Integer earlyBirdPercent = renewalOfferRepository.findFirstByRegistrationRequestId(registration.getId())
                .map(RenewalOffer::getEarlyBirdPercent).orElse(null);
        if (earlyBirdPercent != null && earlyBirdPercent > 0) {
            discount = discount.add(earlyBirdDiscount(baseAmount, earlyBirdPercent, plan.getCurrencyCode()));
            String label = "Early-bird renewal " + earlyBirdPercent + "%";
            reason = reason == null || reason.isBlank() ? label : reason + "; " + label;
            if (reason.length() > 255) reason = reason.substring(0, 255);
        }
        BigDecimal total = baseAmount.subtract(discount);
        if (total.signum() < 0) {
            total = BigDecimal.ZERO; // giảm giá không được vượt quá giá gốc
        }

        // Hạn đóng tính theo ngày của trung tâm, không theo ngày máy chủ (A14-01).
        LocalDate dueDate = plan.getDueDays() != null
                ? clock.today(registration.getPartnerId()).plusDays(plan.getDueDays()) : null;
        // A2-01 / Q4: hạn giữ chỗ kéo dài tới hết ngày hạn đóng. Trước đây job nhả chỗ (mặc định 72 giờ) huỷ luôn phiếu thu
        // còn trong hạn đóng 7 ngày mà app đang báo cho phụ huynh.
        if (dueDate != null && registration.getHoldExpiresAt() != null) {
            LocalDateTime dueEnd = clock.toServer(registration.getPartnerId(), dueDate.atTime(23, 59, 59));
            if (registration.getHoldExpiresAt().isBefore(dueEnd)) {
                registration.extendHold(dueEnd);
                log.info("Seat hold of registration {} extended to the tuition due date {}", registration.getId(), dueDate);
            }
        }

        TuitionCharge charge = TuitionCharge.builder()
                .partnerId(registration.getPartnerId())
                .registrationRequestId(registration.getId())
                .studentId(registration.getStudentId())
                .parentId(registration.getParentId())
                .classId(registration.getClassId())
                .tuitionPlanId(tuitionPlanId)
                .classNameSnapshot(classEntity.getClassName())
                .planNameSnapshot(plan.getName())
                .sessions(sessions)
                .baseAmount(baseAmount)
                .discountAmount(discount)
                .discountReason(reason)
                .totalAmount(total)
                .currencyCode(plan.getCurrencyCode())
                .dueDate(dueDate)
                .note(note)
                .status(TuitionChargeStatus.DUE)
                .build();
        charge = tuitionChargeRepository.save(charge);

        notifyParentAboutCharge(charge);

        log.info("TuitionCharge generated: id={}, registration={}, plan={}, amount={} {}",
                charge.getId(), registrationRequestId, tuitionPlanId, total, plan.getCurrencyCode());
        return charge;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TuitionChargeForParentResponse> listDueForParent(Integer parentId) {
        // A9-02: người giám hộ phụ có quyền đóng tiền thấy cả khoản thu của các con mình được phép đóng.
        List<TuitionCharge> charges = new java.util.ArrayList<>(
                tuitionChargeRepository.findByParentIdAndStatusOrderByCreatedAtDesc(parentId, TuitionChargeStatus.DUE));
        if (guardians != null) {
            List<Integer> payable = guardians.payableStudentIds(parentId);
            if (!payable.isEmpty()) {
                var seen = charges.stream().map(TuitionCharge::getId).collect(java.util.stream.Collectors.toSet());
                tuitionChargeRepository.findByStudentIdInAndStatusOrderByCreatedAtDesc(payable, TuitionChargeStatus.DUE).stream()
                        .filter(c -> !seen.contains(c.getId())).forEach(charges::add);
            }
        }
        return charges.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TuitionChargeForParentResponse getForParent(Integer chargeId, Integer parentId) {
        TuitionCharge charge = findOwnedCharge(chargeId, parentId);
        return toResponse(charge);
    }

    @Override
    @Transactional
    public PaymentIntentResponse createPaymentIntentForParent(Integer chargeId, Integer parentId) {
        TuitionCharge charge = findOwnedCharge(chargeId, parentId);
        if (charge.getStatus() != TuitionChargeStatus.DUE) {
            throw new BusinessException("This payment is no longer awaiting payment.");
        }
        // Dedupe: đã có intent PENDING chưa hết hạn → trả lại link cũ, không
        // tạo orderCode mới (PH tự bấm nhiều lần không nên spam link).
        var existing = tuitionPaymentIntentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.TUITION_CHARGE, chargeId,
                        TuitionPaymentIntentStatus.PENDING, LocalDateTime.now());
        if (existing.isPresent()) {
            // WHY resolve trước khi trả link cũ: cổng đã ngắt thì không phát lại link thanh toán
            // (IPN của link đã phát vẫn được xác minh ở webhook). resolveFor ném 400 khi cổng không ACTIVE.
            tuitionGatewayResolver.resolveFor(charge.getPartnerId());
            var i = existing.get();
            log.info("createPaymentIntentForParent: reuse existing PENDING intent={} for charge={}",
                    i.getId(), chargeId);
            return new PaymentIntentResponse(i.getId(), i.getCheckoutUrl(), null);
        }

        var resolved = tuitionGatewayResolver.resolveFor(charge.getPartnerId());
        // Hỏi CHÍNH vendor đang kết nối thay vì so chuỗi "VND" cứng: center quốc tế nối
        // Stripe thì SGD/USD hợp lệ, còn center dùng PayOS/VNPAY thì vẫn bị chặn ngay ở
        // đây — trước khi phụ huynh bấm và vỡ giữa chừng ở tầng vendor.
        if (!resolved.gateway().supportsCurrency(charge.getCurrencyCode())) {
            throw new BusinessException("The center's payment gateway cannot collect "
                    + charge.getCurrencyCode() + ".");
        }

        TuitionPaymentIntent intent = TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE)
                .sourceRefId(chargeId)
                .partnerId(charge.getPartnerId())
                .provider(resolved.gateway().provider())
                .gatewayPartnerId(resolved.ownerPartnerId()) // L5: merchant nhận tiền
                .amount(charge.getTotalAmount())
                .currencyCode(charge.getCurrencyCode())
                .sessions(charge.getSessions())
                .expiresAt(LocalDateTime.now().plusMinutes(intentTtlMinutes))
                .build();
        intent = tuitionPaymentIntentRepository.save(intent);

        var checkout = resolved.gateway().createCheckout(
                TuitionCheckoutRequest.builder()
                        .orderCode(intent.getId())
                        .amount(charge.getTotalAmount())
                        .currency(charge.getCurrencyCode())
                        .description("Hoc phi")
                        .returnUrl(payOsReturnUrl)
                        .cancelUrl(payOsCancelUrl)
                        .build(),
                resolved.credentials());
        intent.setCheckoutUrl(checkout.checkoutUrl());
        intent.setPaymentLinkId(checkout.paymentLinkId());
        tuitionPaymentIntentRepository.save(intent);

        log.info("TuitionCharge payment intent created: id={}, charge={}, amount={}",
                intent.getId(), chargeId, charge.getTotalAmount());
        return new PaymentIntentResponse(intent.getId(), checkout.checkoutUrl(), checkout.qrCode());
    }

    @Override
    public PaymentIntentResponse createMixedPaymentIntentForParent(Integer chargeId,Integer parentId,
                                                                    Integer actorUserId,OnlineMixedRequest request) {
        // WHY two transactions: createCheckout is network I/O. Holding the charge and credit-account locks
        // while the gateway is slow blocks every credit operation of the student (P1-7).
        PreparedMixedCheckout prepared=new TransactionTemplate(transactions).execute(status ->
                prepareMixedCheckout(chargeId,parentId,actorUserId,request));
        if(prepared.reused())
            return new PaymentIntentResponse(prepared.intentId(),prepared.checkoutUrl(),null);

        com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult checkout;
        try {
            checkout = prepared.resolved().gateway().createCheckout(TuitionCheckoutRequest.builder()
                            .orderCode(prepared.intentId()).amount(prepared.remainder()).currency(prepared.currencyCode())
                            .description("Hoc phi").returnUrl(payOsReturnUrl).cancelUrl(payOsCancelUrl).build(),
                    prepared.resolved().credentials());
        } catch (RuntimeException failure) {
            // Gateway rejected the link: release the hold now instead of leaving it ACTIVE until the sweep.
            cancelPreparedCheckout(prepared.intentId(),prepared.resolved(),null);
            throw failure;
        }
        try {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                TuitionPaymentIntent intent=tuitionPaymentIntentRepository.findById(prepared.intentId()).orElseThrow();
                intent.setCheckoutUrl(checkout.checkoutUrl());
                intent.setPaymentLinkId(checkout.paymentLinkId());
                tuitionPaymentIntentRepository.save(intent);
            });
        } catch (RuntimeException failure) {
            cancelPreparedCheckout(prepared.intentId(),prepared.resolved(),checkout.paymentLinkId());
            throw failure;
        }
        return new PaymentIntentResponse(prepared.intentId(),checkout.checkoutUrl(),checkout.qrCode());
    }

    private PreparedMixedCheckout prepareMixedCheckout(Integer chargeId,Integer parentId,Integer actorUserId,
                                                        OnlineMixedRequest request) {
        TuitionCharge scoped=findOwnedCharge(chargeId,parentId);
        TuitionCharge charge=tuitionChargeRepository.findByIdForUpdate(scoped.getId()).orElseThrow();
        if(charge.getStatus()!=TuitionChargeStatus.DUE || request==null || request.creditAmount()==null
                || request.creditAmount().signum()<=0
                || !validCreditAmount(request.creditAmount(),charge.getCurrencyCode())
                || request.creditAmount().compareTo(charge.getTotalAmount())>=0)
            throw new BusinessException("TUITION_ONLINE_CREDIT_AMOUNT","Use valid credit smaller than the charge total.");
        String requestHash=onlineHoldHash(chargeId,parentId,request.creditAmount());
        var existing=tuitionPaymentIntentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.TUITION_CHARGE,chargeId,TuitionPaymentIntentStatus.PENDING,LocalDateTime.now());
        if(existing.isPresent()) {
            var hold=tuitionCreditHolds.current(existing.get().getId());
            if(hold!=null && hold.requestHash().equals(requestHash))
                return new PreparedMixedCheckout(existing.get().getId(),existing.get().getCheckoutUrl(),null,null,null,true);
            throw new BusinessException("TUITION_ONLINE_CREDIT_HOLD_MISMATCH","A different pending checkout already exists.");
        }
        var student=studentRepository.findById(charge.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: #"+charge.getStudentId()));
        BigDecimal remainder=charge.getTotalAmount().subtract(request.creditAmount());
        var resolved=tuitionGatewayResolver.resolveFor(charge.getPartnerId());
        if(!resolved.gateway().supportsCurrency(charge.getCurrencyCode()))
            throw new BusinessException("The center's payment gateway cannot collect "+charge.getCurrencyCode()+".");
        TuitionPaymentIntent intent=tuitionPaymentIntentRepository.save(TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE).sourceRefId(chargeId).partnerId(charge.getPartnerId())
                .provider(resolved.gateway().provider()).gatewayPartnerId(resolved.ownerPartnerId()).amount(remainder)
                .currencyCode(charge.getCurrencyCode()).sessions(charge.getSessions())
                .expiresAt(LocalDateTime.now().plusMinutes(intentTtlMinutes)).createdBy(actorUserId).build());
        tuitionCreditHolds.reserve(intent,charge,student,request.creditAmount(),requestHash,actorUserId);
        return new PreparedMixedCheckout(intent.getId(),null,remainder,charge.getCurrencyCode(),resolved,false);
    }

    private void cancelPreparedCheckout(Long intentId,
            com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved resolved,
            String paymentLinkId) {
        try {
            resolved.gateway().cancelCheckout(String.valueOf(intentId),paymentLinkId,resolved.credentials());
        } catch (Exception ex) {
            log.warn("Could not cancel orphan mixed checkout intent={}: {}",intentId,ex.getMessage());
        }
        try {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                tuitionCreditHolds.release(intentId);
                tuitionPaymentIntentRepository.findById(intentId).ifPresent(intent -> {
                    if(intent.getStatus()==TuitionPaymentIntentStatus.PENDING) {
                        intent.setStatus(TuitionPaymentIntentStatus.CANCELLED);
                        tuitionPaymentIntentRepository.save(intent);
                    }
                });
            });
        } catch (Exception ex) {
            log.error("Could not release failed mixed checkout intent={}: {}",intentId,ex.getMessage());
        }
    }

    private record PreparedMixedCheckout(Long intentId,String checkoutUrl,BigDecimal remainder,String currencyCode,
                                         com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved resolved,
                                         boolean reused) {}

    private static String onlineHoldHash(Integer chargeId,Integer parentId,BigDecimal creditAmount) {
        String value=chargeId+"|"+parentId+"|"+creditAmount.stripTrailingZeros().toPlainString();
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException impossible) {throw new IllegalStateException(impossible);}
    }

    private static boolean validCreditAmount(BigDecimal amount,String currencyCode) {
        int scale=CurrencyResolver.minorUnitsPerMajor(currencyCode)==1?0:2;
        try {amount.setScale(scale,java.math.RoundingMode.UNNECESSARY);return true;}
        catch(ArithmeticException ex) {return false;}
    }

    /**
     * Báo phụ huynh có khoản học phí mới kèm số tiền — mảnh cuối của vòng tự phục vụ
     * (docs/TUITION_PLAN.md Pha 3).
     *
     * <p><b>WHY báo ở đây chứ không phải lúc duyệt đơn?</b> Lúc duyệt chưa có số tiền
     * nào cả: staff còn phải chọn gói học phí ở bước riêng sau đó. Đây là thời điểm
     * đầu tiên tồn tại một con số để nói với phụ huynh.</p>
     *
     * <p><b>WHY nuốt mọi lỗi?</b> Khoản thu đã ghi xong và đúng. Để một lỗi gửi thông
     * báo (phụ huynh chưa có tài khoản app, OneSignal lỗi mạng) làm rollback cả
     * transaction là đánh đổi sai hoàn toàn — mất bản ghi tiền để đổi lấy một cái
     * push.</p>
     *
     * <p><b>WHY không dùng {@code longValueExact()} để format?</b> Cùng bài học ở
     * {@code RegistrationServiceImpl.formatMoney}: nó ném với mọi số tiền có phần lẻ,
     * và center quốc tế nối Stripe hoàn toàn có gói 120.50 SGD.</p>
     */
    private void notifyParentAboutCharge(TuitionCharge charge) {
        try {
            if (charge.getParentId() == null) return;
            var parent = parentRepository.findById(charge.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;

            Integer rootTenantId = partnerRepository.findById(charge.getPartnerId())
                    .map(Partner::resolveTenantRootId)
                    .orElse(null);
            if (rootTenantId == null) return;

            String lang = tenantLanguageService.uiLangFor(rootTenantId);
            notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.TUITION_DUE_TITLE),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.TUITION_DUE_BODY,
                            nz(charge.getClassNameSnapshot()),
                            ParentNotificationI18n.formatMoney(
                                    charge.getTotalAmount(), charge.getCurrencyCode(), lang)),
                    null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo học phí cho charge {}: {}",
                    charge.getId(), ex.getMessage());
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** {@code base × percent%}, làm tròn theo đồng tiền: VND không có phần lẻ, đồng tiền khác giữ 2 chữ số. */
    static BigDecimal earlyBirdDiscount(BigDecimal base, int percent, String currencyCode) {
        int scale = CurrencyResolver.minorUnitsPerMajor(currencyCode) == 1 ? 0 : 2;
        return base.multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), scale, RoundingMode.HALF_UP);
    }

    /**
     * ROLE-AUDIT P0-11 (Đợt D): nhân viên giảm giá khi sinh khoản thu tối đa
     * {@link FinanceSettings#effectiveMaxDiscountPercentForStaff()}% so với giá gói
     * ({@code baseAmount}), bắt buộc lý do. Chỉ áp cho staff — chủ trường không giới
     * hạn (đã lọc ở call site qua {@code CallerContext.isOwner()}).
     */
    private void assertDiscountWithinStaffCap(BigDecimal baseAmount, BigDecimal discount,
                                              String discountReason, Integer partnerId) {
        if (discountReason == null || discountReason.isBlank()) {
            throw new BusinessException("Please enter a reason when applying a discount.");
        }
        int maxPercent = financeSettingsService.getForTree(partnerId).effectiveMaxDiscountPercentForStaff();
        BigDecimal maxDiscount = baseAmount.multiply(BigDecimal.valueOf(maxPercent))
                .divide(BigDecimal.valueOf(100), RoundingMode.HALF_UP);
        if (discount.compareTo(maxDiscount) > 0) {
            throw new ForbiddenException(
                    ("Staff can discount at most %d%% of the plan price. Larger discounts require the school owner.")
                            .formatted(maxPercent));
        }
    }


    @Override
    public TuitionPaymentSourceType sourceType() {
        return TuitionPaymentSourceType.TUITION_CHARGE;
    }

    /**
     * Áp 1 giao dịch cổng ĐÃ VERIFY chữ ký vào đúng charge — mirror
     * RegistrationServiceImpl/GuestOrderServiceImpl.applyOnlinePayment
     * (idempotent, amount mismatch → không áp dụng). Khoá charge TRƯỚC khi
     * gọi vào {@code registrationService.confirmChargePayment} (tự khoá
     * registration bên trong) — ĐÚNG thứ tự charge→registration mirror
     * {@code confirmInvoice} (xem TuitionChargeRepository
     * .findByRegistrationRequestIdAndStatusForUpdate javadoc, tránh deadlock).
     */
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

        var chargeOpt = tuitionChargeRepository.findByIdForUpdate(intent.getSourceRefId());
        if (chargeOpt.isEmpty()) {
            log.warn("applyOnlinePayment: tuition charge {} không tồn tại (intent={})",
                    intent.getSourceRefId(), intentId);
            return false;
        }
        var charge = chargeOpt.get();
        if (charge.getStatus() != TuitionChargeStatus.DUE) {
            // Đã PAID qua luồng khác (staff xác nhận tay trước) hoặc CANCELLED
            // — không áp lại, tránh cấp MoovPass/ghi ledger 2 lần.
            log.info("applyOnlinePayment: charge {} status={} != DUE — bỏ qua", charge.getId(), charge.getStatus());
            return false;
        }

        var hold=tuitionCreditHolds.current(intentId);
        java.util.Optional<com.moovpark.moovparkbackend.models.Invoice> invoiceOpt;
        if(hold!=null) {
            // Resolve the invoice method BEFORE consuming: a null method must not leave
            // CHARGE_APPLICATION rows committed with no invoice behind them.
            var method=InvoicePaymentMethod.fromProvider(provider);
            if(method==null) {
                log.warn("applyOnlinePayment: provider {} has no invoice method, hold kept ACTIVE intent={}",provider,intentId);
                return false;
            }
            var consumed=tuitionCreditHolds.consume(intent,charge,hold.actorUserId());
            if(consumed==null) {
                log.warn("applyOnlinePayment: credit hold unavailable intent={}",intentId);
                return false;
            }
            invoiceOpt=registrationService.confirmChargePaymentMixed(charge,hold.actorUserId(),
                    new RegistrationService.MixedCreditEvidence(hold.amount(),hold.requestHash(),method,
                            // The gateway merchant owns the money. For a branch that keeps its own PayOS
                            // account, custody must be that node, not always the student's root (P1-4).
                            intent.getGatewayPartnerId()!=null?intent.getGatewayPartnerId():hold.rootTenantId(),
                            null,transactionId,provider));
            if(invoiceOpt.isEmpty()) {
                // Throw so the transaction rolls back the credit applications and CONSUMED hold. The
                // dispatcher catches this, records the captured money as unapplied, and still returns
                // 200 to the gateway (P1-3).
                log.error("applyOnlinePayment: mixed invoice missing for charge {}, rolling back hold intent={}",
                        charge.getId(),intentId);
                throw new BusinessException("TUITION_ONLINE_CREDIT_SETTLEMENT_FAILED",
                        "Hoá đơn chưa xác nhận được; đã hoàn tác khoản tín dụng đã giữ.");
            }
        } else {
            invoiceOpt=registrationService.confirmChargePayment(charge,provider,transactionId,
                    intent.getGatewayPartnerId());
            if (invoiceOpt.isEmpty()) {
                log.warn("applyOnlinePayment: registration của charge {} không còn PAID — bỏ qua", charge.getId());
                return false;
            }
        }

        charge.setStatus(TuitionChargeStatus.PAID);
        charge.setPaidAt(LocalDateTime.now());
        charge.setInvoiceId(invoiceOpt.get().getId());
        tuitionChargeRepository.save(charge);

        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        intent.setPaidAt(LocalDateTime.now());
        intent.setPaidTransactionId(transactionId);
        tuitionPaymentIntentRepository.save(intent);

        log.info("applyOnlinePayment applied: intent={}, charge={}", intentId, charge.getId());
        return true;
    }

    /**
     * Mirror {@link #applyOnlinePayment} cho luồng chuyển khoản tay — staff đã tự
     * đối chiếu ảnh chứng từ với sao kê ngân hàng ({@code ManualPaymentProofServiceImpl
     * .confirm} gọi vào đây SAU KHI đã khoá proof), nên không có "amount mismatch" nào
     * để kiểm — bằng chứng chính là con mắt của staff, không phải một vendor trả về.
     */
    @Override
    @Transactional
    public boolean applyManualPayment(Integer chargeId, com.moovpark.moovparkbackend.models.ManualPaymentProof proof) {
        var chargeOpt = tuitionChargeRepository.findByIdForUpdate(chargeId);
        if (chargeOpt.isEmpty()) {
            log.warn("applyManualPayment: tuition charge {} không tồn tại", chargeId);
            return false;
        }
        var charge = chargeOpt.get();
        if (charge.getStatus() != TuitionChargeStatus.DUE) {
            // Có thể đã PAID qua cổng trong lúc ảnh còn chờ duyệt (race hiếm) hoặc đã
            // CANCELLED — không áp lại, tránh cấp MoovPass/ghi ledger 2 lần. Caller
            // (ManualPaymentProofServiceImpl.confirm) phải hiểu false ở đây là "không
            // xác nhận được nữa", KHÔNG được tự ý đánh dấu proof là CONFIRMED.
            log.info("applyManualPayment: charge {} status={} != DUE — bỏ qua", charge.getId(), charge.getStatus());
            return false;
        }

        var invoiceOpt = registrationService.confirmChargePaymentManual(charge, proof);
        if (invoiceOpt.isEmpty()) {
            log.warn("applyManualPayment: registration của charge {} không còn PAID — bỏ qua", charge.getId());
            return false;
        }

        charge.setStatus(TuitionChargeStatus.PAID);
        charge.setPaidAt(LocalDateTime.now());
        charge.setInvoiceId(invoiceOpt.get().getId());
        tuitionChargeRepository.save(charge);

        log.info("applyManualPayment applied: proof={}, charge={}", proof.getId(), charge.getId());
        return true;
    }

    private TuitionCharge findOwnedCharge(Integer chargeId, Integer parentId) {
        TuitionCharge charge = tuitionChargeRepository.findById(chargeId)
                .orElseThrow(() -> new ResourceNotFoundException("Tuition charge not found: #" + chargeId));
        boolean guardianMayPay = guardians != null && guardians.has(parentId, charge.getStudentId(),
                com.moovpark.moovparkbackend.services.GuardianAccessService.Right.PAY);
        if (!parentId.equals(charge.getParentId()) && !guardianMayPay) {
            throw new ForbiddenException("Charge is outside the caller's scope.");
        }
        return charge;
    }

    private TuitionChargeForParentResponse toResponse(TuitionCharge charge) {
        String studentName = studentRepository.findById(charge.getStudentId())
                .map(Student::getFullName).orElse(null);
        return new TuitionChargeForParentResponse(
                charge.getId(), charge.getStudentId(), studentName, charge.getClassNameSnapshot(),
                charge.getPlanNameSnapshot(), charge.getTotalAmount(), charge.getCurrencyCode(),
                charge.getDueDate(), charge.getStatus(), lastPaymentStatus(charge));
    }

    private String lastPaymentStatus(TuitionCharge charge) {
        return tuitionPaymentIntentRepository
                .findFirstBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(
                        com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType.TUITION_CHARGE, charge.getId())
                .map(i -> i.getStatus().name()).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Integer paidInvoiceIdForParent(Integer chargeId, Integer parentId) {
        TuitionCharge charge = findOwnedCharge(chargeId, parentId);
        if (charge.getStatus() != TuitionChargeStatus.PAID || charge.getInvoiceId() == null) {
            throw new BusinessException("No receipt yet: this charge has not been paid.");
        }
        return charge.getInvoiceId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TuitionChargeForParentResponse> listPaidForParent(Integer parentId) {
        return tuitionChargeRepository.findByParentIdAndStatusOrderByCreatedAtDesc(parentId, TuitionChargeStatus.PAID)
                .stream().map(this::toResponse).toList();
    }
}
