package com.moovpark.moovparkbackend.services.promo.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.PromoCode;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PromoCodeRepository;
import com.moovpark.moovparkbackend.services.promo.PromoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class PromoServiceImpl implements PromoService {

    private final PromoCodeRepository promoRepository;
    private final InvoiceSubscriptionRepository invoiceRepository;

    // WHY KHÔNG @Transactional?
    // -> Method này THROW BusinessException khi mã invalid và caller previewPromo
    //    BẮT lại để trả valid=false. Nếu để @Transactional, exception vượt ranh giới
    //    proxy → tx bị mark rollback-only → previewPromo catch xong vẫn vỡ ở commit
    //    (UnexpectedRollbackException). Chỉ 1 read findByCode → không cần tx riêng;
    //    khi gọi trong prepareCheckout nó tham gia tx của caller bình thường.
    @Override
    public PromoApplication validateForCheckout(String code, long baseAmount, boolean isVnd,
                                                String planCode, String period, boolean isTopup,
                                                Integer partnerId) {
        if (code == null || code.isBlank()) {
            throw new BusinessException("Vui lòng nhập mã giảm giá.");
        }
        String normalized = code.trim().toUpperCase();
        PromoCode promo = promoRepository.findByCode(normalized)
                .orElseThrow(() -> new BusinessException("Mã giảm giá không tồn tại."));

        LocalDateTime now = LocalDateTime.now();
        if (!promo.isLiveAt(now)) {
            throw new BusinessException("Mã giảm giá đã hết hạn hoặc chưa được kích hoạt.");
        }
        if (!promo.hasRemainingRedemptions()) {
            throw new BusinessException("Mã giảm giá đã hết lượt sử dụng.");
        }

        // Trần lượt/KHÁCH — chặn 1 partner dùng đi dùng lại cùng 1 mã (đặc biệt
        // với mã cho phép top-up: mua thêm slot nhiều đợt, ăn giảm giá mọi đợt).
        // Đếm từ invoice đã PAID: đơn bỏ dở không đốt lượt của chính khách đó.
        if (promo.getMaxRedemptionsPerPartner() != null && partnerId != null) {
            long usedByPartner = invoiceRepository.countByPartnerIdAndPromoCodeIdAndPaymentStatus(
                    partnerId, promo.getId(), "PAID");
            if (usedByPartner >= promo.getMaxRedemptionsPerPartner()) {
                throw new BusinessException(promo.getMaxRedemptionsPerPartner() == 1
                        ? "Bạn đã sử dụng mã này rồi."
                        : "Bạn đã dùng hết số lượt cho phép của mã này ("
                                + promo.getMaxRedemptionsPerPartner() + " lượt).");
            }
        }

        // Điều kiện phạm vi áp dụng — khác nhau giữa top-up và upgrade.
        if (isTopup) {
            if (!Boolean.TRUE.equals(promo.getAppliesToTopup())) {
                throw new BusinessException("Mã này không áp dụng cho việc mua thêm slot.");
            }
        } else {
            if (!promo.appliesToPlan(planCode)) {
                throw new BusinessException("Mã không áp dụng cho gói bạn chọn.");
            }
            if (!promo.appliesToPeriod(period)) {
                throw new BusinessException("Mã không áp dụng cho kỳ thanh toán bạn chọn.");
            }
        }

        // Điều kiện đơn tối thiểu.
        Long minOrder = promo.minOrder(isVnd);
        if (minOrder != null && baseAmount < minOrder) {
            throw new BusinessException(
                    "Đơn chưa đạt giá trị tối thiểu để áp dụng mã (tối thiểu " + minOrder + ").");
        }

        long discount = promo.computeDiscount(baseAmount, isVnd);
        if (discount <= 0) {
            throw new BusinessException("Mã không tạo ra giảm giá cho đơn này.");
        }

        long finalAmount = baseAmount - discount;
        return new PromoApplication(promo, discount, baseAmount, finalAmount);
    }

    @Override
    @Transactional
    public void confirmRedemption(Long promoCodeId) {
        if (promoCodeId == null) return;
        int updated = promoRepository.incrementRedeemed(promoCodeId);
        if (updated == 0) {
            // Hết lượt đúng lúc PAID (oversell nhẹ) hoặc mã đã xoá — không huỷ giao
            // dịch, chỉ cảnh báo để admin nắm.
            log.warn("Promo redemption not incremented (out of quota or missing): promoCodeId={}", promoCodeId);
        } else {
            log.info("Promo redemption confirmed: promoCodeId={}", promoCodeId);
        }
    }
}
