package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.AuditChangeContext;
import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.AttachPlanToClassRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.SaveTuitionPlanRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.ClassTuitionPlanSummary;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.TuitionPlanDefaults;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.TuitionPlanSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.repositories.TuitionPlanRepository;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TuitionPlanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.moovpark.moovparkbackend.models.Partner;

/**
 * TuitionPlanServiceImpl — versioning "close old + create new" mirror
 * {@code KeyConfigServiceImpl}, nhưng center tự quản (không phải SYSTEM_ADMIN
 * catalog). Xem docs/TUITION_PLAN.md Pha 1.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TuitionPlanServiceImpl implements TuitionPlanService {

    private final TuitionPlanRepository tuitionPlanRepository;
    private final ClassTuitionPlanRepository classTuitionPlanRepository;
    private final ClassRepository classRepository;
    private final PartnerPaymentProviderRepository paymentProviderRepository;
    private final PartnerRepository partnerRepository;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    /** Website trung tâm cache trang tenant — gói công khai đổi thì phải xả (V17). */
    private final RevalidationService revalidationService;

    @Override
    @Transactional(readOnly = true)
    public List<TuitionPlanSummary> listActive(Integer partnerId) {
        return tuitionPlanRepository.findByPartnerIdAndEffectiveToIsNullOrderByCreatedAtDesc(partnerId)
                .stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TuitionPlanSummary> listHistory(Integer partnerId) {
        return tuitionPlanRepository.findByPartnerIdOrderByEffectiveFromDesc(partnerId)
                .stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TuitionPlanSummary getById(Integer id, Integer partnerId) {
        return toSummary(findOwnedPlan(id, partnerId));
    }

    @Override
    @Transactional
    public TuitionPlanSummary save(SaveTuitionPlanRequest req, Integer partnerId) {
        validate(req, partnerId);
        // TC-E-01: only a name being newly taken is checked, so plans duplicated before stay editable.
        if (req.id() == null) rejectDuplicateName(req, partnerId, null);

        LocalDateTime now = LocalDateTime.now();
        TuitionPlan saved;

        if (req.id() == null) {
            // ──── CREATE NEW ────
            saved = TuitionPlan.builder()
                    .partnerId(partnerId)
                    .name(req.name())
                    .chargeType(req.chargeType())
                    .sessions(req.sessions())
                    .price(req.price())
                    .pricePerSession(req.pricePerSession())
                    .currencyCode(req.currencyCode())
                    .dueDays(req.dueDays())
                    .effectiveFrom(now)
                    .build();
            tuitionPlanRepository.save(saved);
            log.info("TuitionPlan created: partner={}, name={}, chargeType={}",
                    partnerId, req.name(), req.chargeType());
        } else {
            // ──── UPDATE = CLOSE OLD + CREATE NEW ────
            TuitionPlan old = tuitionPlanRepository.findByIdAndEffectiveToIsNull(req.id())
                    .filter(p -> p.getPartnerId().equals(partnerId))
                    .orElseThrow(() -> new BusinessException("Active plan to edit not found: #" + req.id()));
            if (!sameName(old.getName(), req.name())) rejectDuplicateName(req, partnerId, old.getId());
            old.setEffectiveTo(now);
            tuitionPlanRepository.save(old);
            AuditChangeContext.record("tuitionPlan.price", old.getPrice(), req.price());
            AuditChangeContext.record("tuitionPlan.pricePerSession", old.getPricePerSession(), req.pricePerSession());
            // Sửa giá không được âm thầm gỡ gói khỏi website (hoặc tự đưa lên) — chép cờ V17.
            boolean showOnWebsite = old.isShowOnWebsite();

            saved = TuitionPlan.builder()
                    .partnerId(partnerId)
                    .name(req.name())
                    .chargeType(req.chargeType())
                    .sessions(req.sessions())
                    .price(req.price())
                    .pricePerSession(req.pricePerSession())
                    .currencyCode(req.currencyCode())
                    .dueDays(req.dueDays())
                    .effectiveFrom(now)
                    .showOnWebsite(showOnWebsite)
                    .build();
            tuitionPlanRepository.save(saved);
            log.info("TuitionPlan updated: old={}, new={}, partner={}", old.getId(), saved.getId(), partnerId);
            if (showOnWebsite) revalidationService.invalidateByPartnerId(partnerId);
        }

        return toSummary(saved);
    }

    @Override
    @Transactional
    public void close(Integer id, Integer partnerId) {
        TuitionPlan plan = tuitionPlanRepository.findByIdAndEffectiveToIsNull(id)
                .filter(p -> p.getPartnerId().equals(partnerId))
                .orElseThrow(() -> new BusinessException("Active plan to close not found: #" + id));
        plan.setEffectiveTo(LocalDateTime.now());
        tuitionPlanRepository.save(plan);
        log.info("TuitionPlan closed: id={}, partner={}", id, partnerId);
        if (plan.isShowOnWebsite()) revalidationService.invalidateByPartnerId(partnerId);
    }

    @Override
    @Transactional
    public TuitionPlanSummary setShowOnWebsite(Integer id, boolean show, Integer partnerId) {
        TuitionPlan plan = tuitionPlanRepository.findByIdAndEffectiveToIsNull(id)
                .filter(p -> p.getPartnerId().equals(partnerId))
                .orElseThrow(() -> new BusinessException("Active plan not found: #" + id));
        plan.setShowOnWebsite(show);
        tuitionPlanRepository.save(plan);
        revalidationService.invalidateByPartnerId(partnerId);
        log.info("TuitionPlan showOnWebsite={}: id={}, partner={}", show, id, partnerId);
        return toSummary(plan);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClassTuitionPlanSummary> listForClass(Integer classId, Integer partnerId) {
        ClassEntity classEntity = findOwnedClass(classId, partnerId);
        return classTuitionPlanRepository.findActiveByClassId(classId).stream()
                .map(link -> toClassSummary(link, classEntity))
                .toList();
    }

    @Override
    @Transactional
    public void attachToClass(Integer classId, Integer planId, AttachPlanToClassRequest req, Integer partnerId) {
        // WHY không cần so classEntity.getPartnerId() == plan.getPartnerId():
        // findOwnedClass/findOwnedPlan đều lọc theo CÙNG partnerId (caller) rồi
        // — cả 2 chỉ trả về khi đúng owner, nên 2 giá trị NHẤT ĐỊNH bằng nhau
        // sau khi vượt qua cả 2 lookup. So lại là dead code (đã lộ ra lúc viết
        // test). Đơn giản hoá có chủ đích cho v1: chưa hỗ trợ zone dùng gói
        // của root hay ngược lại — xem docs/TUITION_PLAN.md.
        findOwnedClass(classId, partnerId); // guard: chặn gắn gói vào lớp không thuộc caller
        TuitionPlan plan = findOwnedPlan(planId, partnerId);
        if (!plan.isActive()) {
            throw new BusinessException("This tuition plan is closed and cannot be attached to a class.");
        }

        var existing = classTuitionPlanRepository.findByClassIdAndTuitionPlanId(classId, planId);
        ClassTuitionPlan link = existing.orElseGet(() -> ClassTuitionPlan.builder()
                .classId(classId)
                .tuitionPlanId(planId)
                .build());
        BigDecimal priceOverride = req != null ? req.priceOverride() : null;
        AuditChangeContext.record("tuitionPlan.priceOverride", link.getPriceOverride(), priceOverride);
        link.setPriceOverride(priceOverride);
        classTuitionPlanRepository.save(link);
    }

    @Override
    @Transactional
    public void detachFromClass(Integer classId, Integer planId, Integer partnerId) {
        findOwnedClass(classId, partnerId); // guard: chặn xoá link của lớp không thuộc caller
        classTuitionPlanRepository.deleteByClassIdAndTuitionPlanId(classId, planId);
    }

    // ══════════════════════════════════════════════════════════
    //                       HELPERS
    // ══════════════════════════════════════════════════════════

    private TuitionPlan findOwnedPlan(Integer id, Integer partnerId) {
        TuitionPlan plan = tuitionPlanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tuition plan not found: #" + id));
        if (!plan.getPartnerId().equals(partnerId)) {
            throw new ResourceNotFoundException("Tuition plan not found: #" + id);
        }
        return plan;
    }

    private ClassEntity findOwnedClass(Integer classId, Integer partnerId) {
        return classRepository.findByIdAndPartnerId(classId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: #" + classId));
    }

    private void validate(SaveTuitionPlanRequest req, Integer partnerId) {
        if (req.name() == null || req.name().isBlank()) {
            throw new BusinessException("Please name the tuition plan.");
        }
        if (req.chargeType() == null) {
            throw new BusinessException("Please choose how tuition is calculated.");
        }
        if (req.currencyCode() == null || req.currencyCode().isBlank()) {
            throw new BusinessException("Please select a currency.");
        }
        try {
            java.util.Currency.getInstance(req.currencyCode().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Unknown currency code: " + req.currencyCode() + ".");
        }

        // Center đã kết nối cổng thu online thì đồng tiền của gói phải là thứ CHÍNH
        // vendor đó thu được — chặn NGAY LÚC TẠO GÓI thay vì để phụ huynh bấm nút rồi
        // mới vỡ giữa chừng lúc checkout.
        //
        // WHY hỏi gateway thay vì so chuỗi "VND" như trước? PayOS/VNPAY chỉ thu VND,
        // nhưng center quốc tế nối Stripe thì SGD/USD hoàn toàn hợp lệ. Giữ so chuỗi
        // cứng ở đây sẽ khoá luôn tính năng vừa mở, mà lại không hề an toàn hơn.
        rejectCurrencyGatewayCannotCollect(partnerId, req.currencyCode());

        if (req.chargeType() == TuitionChargeType.ONE_TIME) {
            validatePositive(req.price(), "Package price");
        } else {
            validatePositive(req.pricePerSession(), "Price per session");
            if (req.sessions() != null && req.sessions() <= 0) {
                throw new BusinessException("Number of sessions must be greater than 0.");
            }
        }
    }

    private void rejectDuplicateName(SaveTuitionPlanRequest req, Integer partnerId, Integer replacedId) {
        boolean taken = tuitionPlanRepository.findByPartnerIdAndEffectiveToIsNullOrderByCreatedAtDesc(partnerId).stream()
                .anyMatch(p -> !p.getId().equals(replacedId) && sameName(p.getName(), req.name()));
        if (taken) {
            throw new BusinessException("TUITION_PLAN_NAME_TAKEN",
                    "An active tuition plan already has this name. Use a different name.");
        }
    }

    private static boolean sameName(String a, String b) {
        return a != null && b != null && a.strip().equalsIgnoreCase(b.strip());
    }

    private void validatePositive(BigDecimal value, String fieldName) {
        if (value == null || value.signum() <= 0) {
            throw new BusinessException(fieldName + " must be greater than 0.");
        }
    }

    /**
     * Đồng tiền gợi ý cho form tạo gói.
     *
     * <p><b>WHY dùng {@code CurrencyResolver.fromCountry} chứ không phải
     * {@code resolveSubscriptionCurrency}?</b> Hai hàm này trả về hai thứ khác hẳn
     * nhau và rất dễ nhầm. {@code resolveSubscriptionCurrency} chỉ có VND|USD — đó là
     * tiền MOOVPARK thu của center khi bán gói SaaS. Học phí là tiền CENTER thu của
     * phụ huynh, phải là nội tệ nơi họ vận hành, nên dùng bảng rộng (100+ mã) giống
     * lương/hoa hồng/ledger.</p>
     *
     * <p><b>WHY fallback zone → root?</b> Chi nhánh thường không khai country riêng.
     * Mirror đúng fallback đã có ở {@code hasOnlinePaymentGateway} và
     * {@code TuitionPaymentGatewayResolver.resolveFor}.</p>
     *
     * <p><b>WHY country trống thì trả VND chứ không phải mặc định của
     * CurrencyResolver (SGD)?</b> Cột country mới có sau này, mọi dòng dữ liệu cũ đều
     * để trống và toàn bộ là trung tâm Việt Nam. Trả SGD cho nhóm đó là gợi ý sai cho
     * đúng nhóm đông nhất.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public TuitionPlanDefaults getDefaults(Integer partnerId) {
        String country = partnerRepository.findById(partnerId)
                .map(Partner::getCountry)
                .filter(c -> c != null && !c.isBlank())
                .orElseGet(() -> partnerRepository.findById(partnerId)
                        .map(Partner::getParentId)
                        .filter(Objects::nonNull)
                        .flatMap(partnerRepository::findById)
                        .map(Partner::getCountry)
                        .filter(c -> c != null && !c.isBlank())
                        .orElse(null));

        String currency = (country == null) ? "VND" : CurrencyResolver.fromCountry(country);
        return new TuitionPlanDefaults(country, currency);
    }

    /** Mirror TuitionPaymentGatewayResolver.resolveFor fallback (zone → parent), không decrypt credential. */
    /**
     * Ném lỗi khi center ĐÃ kết nối cổng online mà cổng đó không thu được đồng tiền
     * của gói đang tạo.
     *
     * <p><b>WHY im lặng cho qua khi center CHƯA kết nối cổng nào?</b> Trung tâm thu tay
     * (chuyển khoản, tiền mặt) có quyền niêm yết bất kỳ đồng tiền nào — chặn ở đây sẽ
     * cấm oan. Rào thứ hai nằm ở nơi thật sự tạo link thanh toán
     * ({@code TuitionChargeServiceImpl.createPaymentIntentForParent}), nên gói tạo lúc
     * chưa có cổng vẫn không thể lọt xuống vendor sai.</p>
     */
    private void rejectCurrencyGatewayCannotCollect(Integer partnerId, String currencyCode) {
        var config = paymentProviderRepository.findByPartnerId(partnerId)
                .or(() -> partnerRepository.findById(partnerId)
                        .map(com.moovpark.moovparkbackend.models.Partner::getParentId)
                        .filter(Objects::nonNull)
                        .flatMap(paymentProviderRepository::findByPartnerId));
        if (config.isEmpty()) return;

        var gateway = gatewayResolver.gatewayFor(config.get().getProvider());
        if (!gateway.supportsCurrency(currencyCode)) {
            throw new BusinessException("The center is connected to the "
                    + config.get().getProvider() + " gateway — this gateway cannot collect "
                    + currencyCode + ".");
        }
    }

    private TuitionPlanSummary toSummary(TuitionPlan p) {
        return new TuitionPlanSummary(
                p.getId(), p.getPartnerId(), p.getName(), p.getChargeType(), p.getSessions(),
                p.getPrice(), p.getPricePerSession(), p.getCurrencyCode(), p.getDueDays(),
                p.getEffectiveFrom() != null ? p.getEffectiveFrom().toString() : null,
                p.getEffectiveTo() != null ? p.getEffectiveTo().toString() : null,
                p.isActive(), p.isShowOnWebsite());
    }

    private ClassTuitionPlanSummary toClassSummary(ClassTuitionPlan link, ClassEntity classEntity) {
        TuitionPlan plan = link.getTuitionPlan();
        BigDecimal resolved = link.getPriceOverride() != null
                ? link.getPriceOverride()
                : plan.resolveAmount(classEntity.getNumberOfSessions());
        return new ClassTuitionPlanSummary(
                link.getClassId(), link.getTuitionPlanId(), plan.getName(), plan.getChargeType(),
                plan.getCurrencyCode(), link.getPriceOverride(), resolved);
    }
}
