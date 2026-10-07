package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;

import java.util.Optional;

/**
 * AffiliateService — gắn khách với đối tác giới thiệu + ghi hoa hồng.
 *
 * WHY tách khỏi PartnerService/SubscriptionService?
 * -> Cùng lý do PromoService tách khỏi SubscriptionService: affiliate là 1
 *    domain độc lập (đối tác, mã, tỷ lệ %), chỉ MÓC vào 2 điểm hội tụ có sẵn
 *    (đăng ký + PAID) chứ không sở hữu luồng nghiệp vụ chính.
 */
public interface AffiliateService {

    /**
     * Gắn 1 khách hàng mới với đối tác giới thiệu qua mã. NO-OP (không throw)
     * nếu code null/rỗng, mã không tồn tại, affiliate bị khoá, tự giới thiệu,
     * hoặc khách đã được gắn từ trước — đăng ký KHÔNG được phép fail chỉ vì
     * mã giới thiệu sai/hỏng.
     *
     * @param referredType  loại entity khách (PARTNER cho luồng SaaS)
     * @param referredRefId id entity khách vừa tạo
     * @param code          mã giới thiệu user nhập (chưa normalize)
     * @param source        kênh gắn (LINK/MANUAL/ADMIN)
     * @param referredEmail email khách — dùng đối chiếu chống tự giới thiệu bằng email khác
     * @param referredPhone SĐT khách — dùng đối chiếu chống tự giới thiệu
     * @param landingPage   trang đích lúc click (null nếu MANUAL/ADMIN)
     * @param adminUserId   userId SYSTEM_ADMIN gán tay (chỉ khi source=ADMIN)
     */
    void attribute(AffiliateReferredType referredType, Integer referredRefId, String code,
                   AffiliateAttributionSource source, String referredEmail, String referredPhone,
                   String landingPage, Integer adminUserId);

    /**
     * Ghi hoa hồng Luồng 1 (SaaS Professional) khi 1 hoá đơn UPGRADE Professional
     * PAID lần đầu của khách đã được referral. NO-OP nếu: không có referral,
     * không phải UPGRADE, không phải plan Professional, khách đã có commission
     * SAAS_INVOICE trước đó (chỉ tính khách mới), hoặc không có rule hiệu lực.
     *
     * PHẢI gọi trong CÙNG transaction với applyPaidInvoice — khác email (chỉ
     * cần gửi lại được), ghi sai/thiếu 1 dòng tiền không tự sửa được.
     */
    void accrueSaas(InvoiceSubscription invoice);

    /**
     * Hoá đơn SaaS đã được hoàn tiền TOÀN BỘ (refund/chargeback) → hoa hồng của nó không
     * còn cơ sở. Dòng chưa chi (HOLD/APPROVED, chưa vào payout) → REJECTED. Dòng đã chi
     * hoặc đã nằm trong payout → ghi 1 dòng điều chỉnh ÂM (APPROVED) để trừ vào lần chi
     * sau. Idempotent: gọi lại không ghi thêm dòng âm thứ hai.
     *
     * PHẢI gọi trong CÙNG transaction với việc đánh dấu invoice REFUNDED.
     */
    void reverseSaas(InvoiceSubscription invoice, String reason);

    /**
     * Ghi hoa hồng Luồng 2 (MoovOS Franchise/Scale-up) khi 1 kỳ royalty chuyển
     * sang COLLECTED (đã thu tiền thật). Công thức: commission = period.feeAmount
     * (phần MoovPark ĐÃ THU) × rule.commissionPercent — đúng spec "đối tác nhận
     * 10% của phần Moov Park nhận được", KHÔNG phải % trên gross gốc của trung tâm.
     *
     * NO-OP nếu: không có referral cho partner đó, rule MOOVOS_FRANCHISE không
     * hiệu lực, affiliate không ACTIVE/không đủ feature gate, hoặc đã đạt trần
     * recurringMonths (nếu rule giới hạn số kỳ trả).
     *
     * PHẢI gọi trong CÙNG transaction với RoyaltyService.markCollected — cùng lý
     * do accrueSaas: ghi thiếu 1 dòng tiền không tự sửa được.
     */
    void accrueRoyalty(RoyaltyPeriod period);

    /**
     * Thử áp {@code code} như MÃ GIẢM GIÁ của 1 affiliate lúc checkout (mua/nâng
     * cấp gói) — KHÁC promo_codes (2 hệ thống độc lập). Trả {@code empty} nếu
     * code KHÔNG khớp affiliate account nào đang ACTIVE — caller (checkout) khi
     * đó thử tiếp như promo code thường.
     *
     * <p>Nếu khớp affiliate ACTIVE nhưng KOL không cấu hình
     * {@code customerDiscountPercent} (NULL/0), vẫn trả về (discountAmount=0) —
     * mã đó VẪN hợp lệ để dùng ở bước checkout: khách không được giảm giá, nhưng
     * hệ thống vẫn ghi nhận để {@link #attribute} chạy ở applyPaidInvoice (gắn
     * referral LÚC MUA GÓI cho khách CŨ chưa từng gắn — xem AdminRevenueService
     * doc "A1"). Không throw — mọi lỗi validate coi như "không khớp", để caller
     * tự quyết định báo lỗi mã không hợp lệ.</p>
     *
     * @param baseAmount đơn giá TRƯỚC giảm, đơn vị nhỏ nhất theo currency
     * @param isVnd      true = VND, false = SGD cents
     */
    Optional<AffiliateCheckoutDiscount> resolveCheckoutDiscount(String code, long baseAmount, boolean isVnd);

    record AffiliateCheckoutDiscount(
            AffiliateAccount affiliate, long discountAmount, long baseAmount, long finalAmount) {}
}
