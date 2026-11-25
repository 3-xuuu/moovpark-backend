package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Hóa đơn đăng ký subscription gói dịch vụ MoovPark.
 * WHY: OrderId được đánh unique index để phục vụ idempotency check khi VNPay
 *      gọi callback nhiều lần — không để partner bị charge 2 lần.
 */
@Entity
@Table(
    name = "invoice_subscriptions",
    uniqueConstraints = @UniqueConstraint(name = "UC_InvoiceSub_OrderId", columnNames = "order_id")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "order_id", nullable = false, length = 50)
    private String orderId;

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 0)
    private BigDecimal totalAmount;

    /**
     * Tiền tệ THỰC THU qua cổng thanh toán — luôn khớp với số tiền gateway báo về,
     * vì {@code PaymentServiceImpl.verifyAmount()} so sánh trực tiếp với
     * {@link #totalAmount}. VND cho đơn VNPAY; USD cho đơn PayPal của khách quốc tế
     * (từ 2026-10-07, không còn quy đổi).
     */
    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "VND";

    /**
     * Tiền tệ NIÊM YẾT cho khách — "USD" với khách quốc tế, NULL khi giá niêm yết
     * đã trùng tiền thực thu (khách VN).
     *
     * <p><b>WHY tách khỏi {@link #currency}?</b> Khách quốc tế thấy giá $99 nhưng
     * VNPAY chỉ thu được VND. Gộp một cột thì hoặc mất giá niêm yết (không xuất
     * được hoá đơn/không đối chiếu được với bảng giá), hoặc mất số tiền thực thu
     * (amount-check ở callback rớt oan). Phải giữ cả hai. Xem {@code SettlementConverter}.</p>
     */
    @Column(name = "display_currency", length = 10)
    private String displayCurrency;

    /** Số tiền NIÊM YẾT ở đơn vị nhỏ nhất của {@link #displayCurrency} (9900 = $99.00). */
    @Column(name = "display_amount", precision = 18, scale = 0)
    private BigDecimal displayAmount;

    /**
     * Tỷ giá đã dùng để quy đổi tại thời điểm tạo đơn (1 đơn vị displayCurrency = ? VND).
     *
     * <p>Snapshot BẮT BUỘC, không được suy lại từ config lúc đọc: tỷ giá config có
     * thể đã đổi sau nhiều tháng, còn hoá đơn thì phải tái lập được y nguyên.</p>
     */
    @Column(name = "fx_rate", precision = 18, scale = 6)
    private BigDecimal fxRate;

    @Column(name = "transaction_id", length = 50)
    private String transactionId;

    /**
     * Stripe Checkout Session ID — lưu lại lúc tạo checkout (KHÔNG phải lúc PAID).
     * WHY: Stripe không có API tra cứu session theo orderId (client_reference_id
     * không filter được qua Session.list, cũng không có Session.search). Đường
     * DUY NHẤT đối soát lại là Session.retrieve(sessionId) — phải tự giữ ID này
     * mới reconcile được khi webhook miss. Xem StripeGateway.queryTransaction.
     */
    @Column(name = "stripe_session_id", length = 255)
    private String stripeSessionId;

    /**
     * Cổng đã tạo checkout: VNPAY | STRIPE | PAYPAL (tên enum PaymentProvider).
     *
     * <p>WHY phải lưu? Từ 2026-10-07 partner quốc tế đi PayPal, VN đi VNPAY. Đối soát
     * (reconcile) phải hỏi ĐÚNG cổng đã tạo đơn — suy lại từ country của partner sẽ sai
     * với đơn VNPAY cũ của khách quốc tế, hoặc khi PayPal tạm tắt rơi về VNPAY.</p>
     *
     * <p>Với PAYPAL, {@link #stripeSessionId} giữ PayPal order id (cột cũ dùng chung làm
     * "mã đơn phía provider" — đổi tên cột sẽ vỡ instance đang chạy lúc deploy).</p>
     */
    @Column(name = "payment_provider", length = 20)
    private String paymentProvider;

    @Column(name = "payment_status", nullable = false, length = 20)
    @Builder.Default
    private String paymentStatus = "PENDING"; // PENDING | PAID | FAILED

    @Column(name = "payment_date")
    private LocalDateTime paymentDate;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "billing_address", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String billingAddress;

    private String country;
    private String city;

    @Column(name = "zip_code")
    private String zipCode;

    @Column(name = "full_name", length = 100)
    private String fullName;

    private String username;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;

    @Column(columnDefinition = "TEXT", name = "phone_number")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phoneNumber;

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    /**
     * WHY lưu billingPeriod trong invoice?
     * -> Khi callback thành công, cần biết user mua MONTHLY hay YEARLY
     *    để set subscriptionExpiry đúng (+1 tháng vs +12 tháng).
     *    Không thể đoán từ totalAmount vì currency khác nhau (VND vs USD).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_period", length = 10)
    @Builder.Default
    private BillingPeriod billingPeriod = BillingPeriod.MONTHLY;

    // ────────────────────────────────────────────────────────────────────
    // Pricing snapshot — lock giá tại thời điểm tạo checkout.
    //
    // WHY snapshot vào invoice thay vì JOIN plan_pricing theo created_at?
    // -> 1. Race condition: SYSTEM_ADMIN có thể đổi giá giữa lúc create
    //      checkout và lúc callback success. Snapshot tránh sai amount.
    //   2. Legal: hóa đơn phải immutable — snapshot là copy độc lập.
    //   3. Performance: report doanh thu chỉ scan invoice, không JOIN history.
    // ────────────────────────────────────────────────────────────────────

    /** FK đến plan_pricing row được dùng để tính giá invoice này. */
    @Column(name = "pricing_id")
    private Integer pricingId;

    /** Base price 1 tháng (VND) tại lúc mua — đã áp discount nếu có. */
    @Column(name = "unit_price_vnd")
    private Long unitPriceVnd;

    @Column(name = "unit_price_sgd_cents")
    private Long unitPriceSgdCents;

    /** Base price 1 tháng (EUR cents) tại lúc mua — song song unitPriceSgdCents (USD). Từ 2026-09-05. */
    @Column(name = "unit_price_eur_cents")
    private Long unitPriceEurCents;

    @Column(name = "extra_partner_price_vnd")
    private Long extraPartnerPriceVnd;

    @Column(name = "extra_partner_price_sgd_cents")
    private Long extraPartnerPriceSgdCents;

    @Column(name = "extra_partner_price_eur_cents")
    private Long extraPartnerPriceEurCents;

    /** Quota Partner đã mua — để update Partner.partnerQuota khi callback PAID. */
    @Column(name = "partner_quota")
    private Integer partnerQuota;

    /**
     * Tổng block HS mua thêm (absolute) — set Partner.extraStudentBlocks khi PAID.
     * Chỉ có giá trị với purchaseType=TOP_UP_STUDENT. Snapshot giá block ở
     * extra_partner_price_* (tái dụng cột, không thêm cột giá mới cho invoice).
     */
    @Column(name = "student_blocks")
    private Integer studentBlocks;

    /** % discount áp dụng (0-100). Lưu lại để hiển thị hóa đơn / audit. */
    @Column(name = "discount_percent", precision = 5, scale = 2)
    private BigDecimal discountPercent;

    // ────────────────────────────────────────────────────────────────────
    // Promo / voucher code snapshot — lock mã + số tiền giảm tại lúc checkout.
    //
    // WHY snapshot thay vì JOIN promo_codes runtime?
    //   • totalAmount = giá gốc - promoDiscountAmount. Hoá đơn phải immutable.
    //   • promoCodeId = "log redemption" gọn: đếm lượt 1 mã đã dùng = COUNT
    //     invoice PAID có promoCodeId này (không cần bảng redemptions riêng).
    // ────────────────────────────────────────────────────────────────────

    /** FK đến promo_codes — null nếu đơn không dùng mã. */
    @Column(name = "promo_code_id")
    private Long promoCodeId;

    /** Mã (UPPERCASE) đã áp — snapshot để hiển thị hoá đơn. */
    @Column(name = "promo_code", length = 40)
    private String promoCode;

    /** Số tiền đã giảm nhờ promo (đơn vị theo currency của đơn). */
    @Column(name = "promo_discount_amount")
    private Long promoDiscountAmount;

    // ────────────────────────────────────────────────────────────────────
    // Affiliate checkout discount — TÁCH KHỎI promo (2 hệ thống độc lập, 1 đơn
    // chỉ dùng 1 trong 2 — xem SubscriptionServiceImpl.applyDiscountIfPresent).
    // Snapshot để applyPaidInvoice biết cần attribute() theo mã nào.
    // ────────────────────────────────────────────────────────────────────

    /** Mã affiliate (UPPERCASE) đã áp như mã giảm giá lúc checkout. Null nếu không dùng. */
    @Column(name = "affiliate_discount_code", length = 12)
    private String affiliateDiscountCode;

    /** Số tiền đã giảm nhờ mã affiliate (đơn vị theo currency của đơn). */
    @Column(name = "affiliate_discount_amount")
    private Long affiliateDiscountAmount;

    /**
     * Loại giao dịch: "UPGRADE" (đổi plan + extend expiry) hoặc "TOP_UP"
     * (chỉ tăng quota, giữ nguyên plan và expiry).
     *
     * WHY string thay vì enum trong DB?
     * -> Hibernate native enum mapping rườm rà với MSSQL. String + CHECK
     *    constraint ở DB level đủ an toàn. Code-level dùng const string.
     */
    @Column(name = "purchase_type", nullable = false, length = 20)
    @Builder.Default
    private String purchaseType = "UPGRADE";

    /**
     * Credit for the unused time of the previous plan on an upgrade, stored as a NEGATIVE
     * amount (smallest currency unit) so it renders as a deduction line. Null = no credit.
     */
    @Column(name = "proration_credit")
    private Long prorationCredit;

    /** Optional AI add-on fulfilled atomically with a subscription upgrade. */
    @Column(name = "ai_addon_tier", length = 20)
    private String aiAddonTier;

    /** Comma-separated {@code FlexibleAddonCode} values bundled with a plan upgrade. */
    @Column(name = "flexible_addon_codes", length = 160)
    private String flexibleAddonCodes;

    /** Code used by a standalone FLEX_ADDON invoice. */
    @Column(name = "addon_code", length = 40)
    private String addonCode;

    /** Snapshot of the Talent renewal disclosure accepted at checkout. */
    @Column(name = "talent_renewal_terms_accepted", nullable = false)
    @Builder.Default
    private Boolean talentRenewalTermsAccepted = false;

    @Column(name = "talent_terms_version", length = 40)
    private String talentTermsVersion;

    // ────────────────────────────────────────────────────────────────────
    // Corporate invoice info (Hoa don VAT) — user co the request khi checkout.
    //
    // WHY tach khoi fullName/address cu?
    //   • fullName/address luu thong tin NGUOI MUA (buyer = partner.name).
    //   • companyName/taxCode/invoiceEmail la PHAP NHAN (legal entity).
    //   Hai khai niem khac nhau ve phap ly thue — khong duoc gop chung.
    //
    // WHY invoiceRequested flag rieng thay vi suy ra tu companyName != null?
    //   Indexable + filter nhanh trong query "nhung invoice can xuat hoa don".
    //   Cung phong truong hop user nhap chu cong ty roi bo tick checkbox →
    //   companyName con sot data nhung khong yeu cau xuat.
    // ────────────────────────────────────────────────────────────────────

    @Column(name = "invoice_requested", nullable = false)
    @Builder.Default
    private Boolean invoiceRequested = false;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "tax_code", length = 20)
    private String taxCode;

    /** Email ke toan nhan hoa don VAT — co the khac buyer email. */
    @Column(columnDefinition = "TEXT", name = "invoice_email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invoiceEmail;

    /**
     * Workflow state cho viec xuat HDDT (Phuong an C — thu cong qua portal
     * nha cung cap). MVP chua tich hop API; field nay de track:
     *   NONE     — user khong yeu cau
     *   PENDING  — user yeu cau, admin chua xuat
     *   ISSUED   — admin da xuat tren portal MISA/VNPT
     *   FAILED   — admin thu xuat nhung loi
     */
    @Column(name = "einvoice_status", nullable = false, length = 20)
    @Builder.Default
    private String einvoiceStatus = "NONE";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    /** TC-F-04: payable-by date of a renewal invoice (end of the paid period). NULL = not subject to dunning. */
    @Column(name = "due_date")
    private LocalDateTime dueDate;

    /** Highest overdue reminder already sent (0, 1, 3 or 7 days). */
    @Column(name = "dunning_stage", nullable = false)
    @Builder.Default
    private Integer dunningStage = 0;

    @Column(name = "dunning_last_sent_at")
    private LocalDateTime dunningLastSentAt;

    @Column(name = "dunning_demoted_at")
    private LocalDateTime dunningDemotedAt;

    @Column(name = "dunning_closed_at")
    private LocalDateTime dunningClosedAt;
}
