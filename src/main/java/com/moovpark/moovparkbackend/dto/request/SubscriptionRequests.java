package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Request DTOs cho Subscription module.
 */
public class SubscriptionRequests {

    /**
     * Thong tin xuat hoa don cong ty (Corporate Invoice) — optional.
     *
     * WHY tach record rieng thay vi flatten 4 field len UpgradeRequest?
     *   1. Nullable theo NHOM: hoac all 4 field co, hoac null toan bo. Flatten
     *      se khong dien dat duoc rang buoc nay → BE phai check thu cong.
     *   2. Tai su dung cho TopUpRequest sau nay (cung can xuat hoa don).
     *
     * WHY validate o DTO layer thay vi service?
     *   Bean Validation chay TRUOC khi vao controller method body → fail-fast,
     *   tra HTTP 400 chuan voi field-level error message → FE bind toast / inline
     *   error dung cho. Service-level validate phai throw exception → kem UX.
     */
    public record InvoiceInfo(
            @NotBlank(message = "Company name is required")
            @Size(max = 255, message = "Company name must be at most 255 characters")
            String companyName,

            // WHY regex 10 hoac 13 chu so (co the co dau "-")?
            //   MST Viet Nam: 10 chu so (DN chinh) hoac 10-3 (chi nhanh).
            //   Khop voi CHECK constraint trong migration V20260525_03 → catch
            //   sai format som, tranh save vao DB roi DB reject.
            @NotBlank(message = "Tax ID is required")
            @Pattern(regexp = "^\\d{10}(-?\\d{3})?$",
                     message = "Tax ID must be 10 digits, or 10 digits + '-' + 3 digits")
            String taxCode,

            @Size(max = 500, message = "Address must be at most 500 characters")
            String address,

            @NotBlank(message = "Invoice email is required")
            @Email(message = "Invalid email")
            @Size(max = 100)
            String email
    ) {}

    /**
     * Request tạo checkout session cho upgrade gói.
     *
     * WHY billingPeriod nullable thay vì @NotNull?
     * -> Backward compatibility: client cũ chưa gửi field này → default MONTHLY.
     *
     * WHY centerCount nullable?
     * -> Chỉ PROFESSIONAL_PLUS cần (slider số trung tâm). Plan khác → ignore.
     *    Null → fallback về minCenters của plan tương ứng.
     *
     * WHY invoice nullable + @Valid?
     *   Nullable: user co the khong yeu cau xuat hoa don (phan lon ca nhan).
     *   @Valid: NEU co object, cascade validate cac field ben trong InvoiceInfo
     *           → bean validation chay deep. Khong co @Valid → object con sot
     *           field invalid van qua duoc.
     */
    public record UpgradeRequest(
            @NotBlank(message = "Plan name is required")
            String planName,
            BillingPeriod billingPeriod,
            Integer centerCount,
            @Valid InvoiceInfo invoice,
            // Mã giảm giá (optional). Null/blank = không áp. Server re-validate + re-tính.
            @Size(max = 40)
            String promoCode,
            /** Optional Moov AI tier bundled into the same upgrade payment. */
            @Size(max = 20)
            String aiAddonTier,
            /** Optional Professional flexible add-ons bundled into the same checkout. */
            @Size(max = 2)
            List<@Size(max = 40) String> flexibleAddonCodes,
            /** Required when TALENT_NETWORK is selected. */
            Boolean talentRenewalTermsAccepted,
            @Size(max = 40)
            String talentTermsVersion,
            /**
             * Tỷ giá quy đổi mà FE ĐÃ HIỂN THỊ cho khách ở màn xác nhận (giá trị lấy từ
             * {@code SubscriptionResponses.settlementRate}).
             *
             * <p>Gửi lên để khách bị trừ ĐÚNG số tiền đã thấy: tỷ giá USD/VND là tỷ giá
             * thị trường có cache theo giờ, nên nó đổi được giữa lúc khách xem giá và lúc
             * khách bấm Thanh toán. Lệch quá ngưỡng cho phép thì server TỪ CHỐI và yêu
             * cầu tải lại trang — xem {@code SettlementConverter.toSettlement}.</p>
             *
             * <p>Null với khách VN (không có quy đổi nào) và với client cũ chưa gửi field
             * này — khi đó server rơi về tỷ giá hiện tại như trước.</p>
             */
            BigDecimal quotedFxRate,
            /**
             * Cổng FE đã hiện trên màn xác nhận ("vnpay" | "paypal", lấy từ
             * SubscriptionOverview.paymentProvider). Lệch với cổng thật → BE từ chối, buộc
             * khách xem lại số tiền. Null = client cũ, bỏ qua kiểm tra.
             */
            String expectedProvider
    ) {
        public BillingPeriod effectiveBillingPeriod() {
            return billingPeriod != null ? billingPeriod : BillingPeriod.MONTHLY;
        }
    }

    /** Schedule a downgrade to take effect at the end of the current period. */
    public record DowngradeRequest(
            @NotBlank(message = "Plan name is required")
            String planName
    ) {}
}
