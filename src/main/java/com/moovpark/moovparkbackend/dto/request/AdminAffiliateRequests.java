package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.AffiliateDocType;
import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Request DTOs cho Admin Affiliate module (SYSTEM_ADMIN). Mirror pattern của
 * AdminPricingRequests (append-only rule) + PromoRequests (CRUD account).
 */
public class AdminAffiliateRequests {

    /** Tạo tỷ lệ hoa hồng mới — APPEND-ONLY, xem AffiliateRule. */
    public record CreateRuleRequest(
            @NotNull AffiliateProductLine productLine,

            @NotNull @DecimalMin(value = "0.01", message = "commissionPercent must be > 0")
            @DecimalMax(value = "100", message = "commissionPercent must be <= 100")
            BigDecimal commissionPercent,

            /** Không dùng cho gói Moov OS (luôn trả 1 lần); chỉ còn trên tỷ lệ royalty cũ. */
            @Min(value = 0, message = "recurringMonths must be >= 0")
            Integer recurringMonths,

            LocalDateTime validFrom,
            LocalDateTime validTo,
            String note,

            /** true (mặc định) = tự đóng rule cũ cùng productLine đang active. */
            Boolean autoClose
    ) {
        public boolean effectiveAutoClose() {
            return autoClose == null || autoClose;
        }
    }

    public record CreateAccountRequest(
            @NotNull AffiliateReferrerType referrerType,

            /** NULL chỉ hợp lệ khi referrerType=STANDALONE. */
            Integer referrerRefId,

            /** Tư cách pháp lý — mặc định INDIVIDUAL nếu không truyền. Xem AffiliateEntityKind. */
            AffiliateEntityKind entityKind,

            /**
             * Mã giới thiệu tự đặt (vanity code), vd "LANANH10". Bỏ trống = hệ
             * thống sinh hex ngẫu nhiên như cũ.
             *
             * <p>WHY chỉ cho đặt LÚC TẠO, không cho sửa? Mã đã phát ra ngoài
             * (link, banner, video của KOL) — đổi là làm chết mọi thứ đã in ra.</p>
             *
             * <p>Mã bị từ chối nếu trùng mã affiliate khác HOẶC trùng promo code:
             * checkout ưu tiên mã affiliate nên trùng sẽ âm thầm vô hiệu hoá mã
             * khuyến mãi cùng tên.</p>
             */
            @Pattern(regexp = "^[A-Za-z0-9]{4,12}$",
                    message = "Code must contain only letters and digits, 4–12 characters long")
            String code,

            @NotBlank String displayName,
            String email,
            String phone,
            String taxId,

            // ----- Địa chỉ (chung) -----
            String addressLine,
            String ward,
            String district,
            String province,
            @Size(max = 2) String countryCode,
            String postalCode,

            // ----- Pháp lý CÁ NHÂN (entityKind=INDIVIDUAL) -----
            String idNumber,
            LocalDate idIssuedDate,
            String idIssuedPlace,
            LocalDate dateOfBirth,

            // ----- Pháp lý TỔ CHỨC (entityKind=ORGANIZATION) -----
            String legalName,
            String businessRegNo,
            String repName,
            String repTitle,

            // ----- Ngân hàng -----
            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            String bankBranch,
            String swiftCode,

            /**
             * % khấu trừ thuế tại nguồn trước khi chi payout. NULL = tự động gợi ý
             * theo entityKind lúc tạo (10 cho INDIVIDUAL, 0 cho ORGANIZATION) —
             * xem AdminAffiliateController#defaultWithholdingPercent.
             */
            @DecimalMin(value = "0", message = "withholdingPercent must be >= 0")
            @DecimalMax(value = "100", message = "withholdingPercent must be <= 100")
            BigDecimal withholdingPercent,

            /**
             * % giảm giá cho KHÁCH khi dùng mã của KOL này lúc checkout — mức đàm
             * phán riêng, KHÔNG có mức chung (10%/5%/3%...). Null/0 = mã chỉ gắn
             * referral, không giảm giá gì. Không giới hạn trần — admin tự chịu
             * trách nhiệm khi đàm phán.
             */
            @DecimalMin(value = "0", message = "customerDiscountPercent must be >= 0")
            @DecimalMax(value = "100", message = "customerDiscountPercent must be <= 100")
            BigDecimal customerDiscountPercent,

            /** Hạn cuối được giảm giá (null = không hết hạn). Không đụng hiệu lực của mã. */
            LocalDateTime discountValidTo,

            /** Trần số đơn được giảm bằng mã này (null = không giới hạn). */
            @Min(value = 1, message = "discountMaxRedemptions must be >= 1")
            Integer discountMaxRedemptions,

            /**
             * % hoa hồng riêng cho affiliate này — đè mức chung của AffiliateRule.
             * Null/0 = ăn theo rule chung.
             */
            @DecimalMin(value = "0", message = "commissionPercentOverride must be >= 0")
            @DecimalMax(value = "100", message = "commissionPercentOverride must be <= 100")
            BigDecimal commissionPercentOverride
    ) {}

    /** PATCH — null = giữ nguyên. */
    public record UpdateAccountRequest(
            AffiliateEntityKind entityKind,
            String displayName,
            String email,
            String phone,
            String taxId,

            String addressLine,
            String ward,
            String district,
            String province,
            @Size(max = 2) String countryCode,
            String postalCode,

            String idNumber,
            LocalDate idIssuedDate,
            String idIssuedPlace,
            LocalDate dateOfBirth,

            String legalName,
            String businessRegNo,
            String repName,
            String repTitle,

            String bankName,
            String bankAccountNo,
            String bankAccountHolder,
            String bankBranch,
            String swiftCode,

            @DecimalMin(value = "0", message = "withholdingPercent must be >= 0")
            @DecimalMax(value = "100", message = "withholdingPercent must be <= 100")
            BigDecimal withholdingPercent,

            String status, // ACTIVE | SUSPENDED

            /** PATCH — null = giữ nguyên. Truyền 0 tường minh để TẮT giảm giá. */
            @DecimalMin(value = "0", message = "customerDiscountPercent must be >= 0")
            @DecimalMax(value = "100", message = "customerDiscountPercent must be <= 100")
            BigDecimal customerDiscountPercent,

            /** PATCH — null = giữ nguyên. Xoá hạn bằng {@link #clearDiscountValidTo}. */
            LocalDateTime discountValidTo,

            /**
             * Cờ xoá hạn giảm giá về "không hết hạn".
             *
             * WHY cần cờ riêng thay vì gửi null? -> Trong PATCH, null đã mang nghĩa
             * "giữ nguyên"; không có giá trị nào của LocalDateTime diễn đạt được
             * "bỏ hạn" (khác với các field số dùng 0 tường minh).
             */
            Boolean clearDiscountValidTo,

            /** PATCH — null = giữ nguyên. Truyền 0 tường minh để BỎ trần lượt. */
            @Min(value = 0, message = "discountMaxRedemptions must be >= 0")
            Integer discountMaxRedemptions,

            /** PATCH — null = giữ nguyên. Truyền 0 tường minh để về lại rule chung. */
            @DecimalMin(value = "0", message = "commissionPercentOverride must be >= 0")
            @DecimalMax(value = "100", message = "commissionPercentOverride must be <= 100")
            BigDecimal commissionPercentOverride
    ) {}

    /** Admin quyết định KYC — VERIFIED mở khoá chi tiền, REJECTED kèm lý do. */
    public record DecideKycRequest(
            @NotNull com.moovpark.moovparkbackend.models.enums.AffiliateKycStatus status, // VERIFIED | REJECTED
            String reason
    ) {}

    /** Upload 1 chứng từ hồ sơ — file đã lên storage trước qua endpoint upload chung, đây chỉ lưu URL. */
    public record UploadDocumentRequest(
            @NotNull AffiliateDocType docType,
            @NotBlank String fileUrl
    ) {}

    /** Admin từ chối 1 chứng từ cụ thể (yêu cầu nộp lại), khác reject toàn bộ KYC. */
    public record RejectDocumentRequest(
            @NotBlank String reason
    ) {}

    /** Admin Override — gán tay 1 khách cho affiliate (chốt deal qua điện thoại/Hyper Live). */
    public record AdminAttributeRequest(
            @NotNull AffiliateReferredType referredType,
            @NotNull Integer referredRefId
    ) {}

    /** Từ chối 1 dòng hoa hồng đang HOLD/APPROVED — kèm lý do cho audit. */
    public record RejectCommissionRequest(
            @NotBlank String reason
    ) {}

    /** Từ chối 1 hồ sơ KOL tự đăng ký — lý do được gửi kèm trong mail báo. */
    public record RejectAccountRequest(
            @NotBlank String reason
    ) {}

    /**
     * Tạo 1 dòng hoa hồng ĐIỀU CHỈNH TAY cho 1 affiliate.
     *
     * <p>3 tình huống dùng tới:</p>
     * <ul>
     *   <li><b>Bù dòng từ chối nhầm</b> — REJECTED không có đường quay lại và
     *       accrual tự động chỉ chạy 1 lần/hoá đơn.</li>
     *   <li><b>Clawback</b> (amount ÂM) — khách được hoàn tiền/chargeback sau khi
     *       hoa hồng đã duyệt hoặc đã chi.</li>
     *   <li><b>Thưởng</b> — deal chốt ngoài hệ thống, thưởng chiến dịch.</li>
     * </ul>
     */
    public record CreateAdjustmentRequest(
            /** Đơn vị NHỎ NHẤT của currency (VND nguyên, SGD/USD cents) — mirror mọi dòng hoa hồng khác. */
            @NotNull(message = "amount is required") Long amount,

            @NotBlank(message = "currency is required") @Size(max = 10) String currency,

            /** Bắt buộc — dòng tay không có chứng từ gốc nên lý do LÀ dấu vết audit. */
            @NotBlank(message = "reason is required") @Size(max = 255) String reason,

            /** Optional — gắn dòng này vào 1 khách cụ thể của chính affiliate đó. */
            Long referralId
    ) {}

    /**
     * Gộp commission APPROVED cùng affiliate + currency thành 1 payout DRAFT.
     *
     * <p>{@code commissionIds} bỏ trống = gộp TẤT CẢ (hành vi cũ). Truyền danh
     * sách = chỉ gộp đúng những dòng đó — cần khi muốn chi trước một phần và giữ
     * lại dòng đang tranh chấp, thay vì phải huỷ cả payout rồi làm ngoài hệ thống.</p>
     */
    public record CreatePayoutRequest(
            @NotNull Long affiliateId,
            @NotBlank String currency,
            String note,
            List<Long> commissionIds
    ) {}

    /**
     * Duyệt nhiều dòng hoa hồng trong 1 lần.
     *
     * <p>WHY cần? Hoa hồng royalty sinh theo THÁNG cho từng đối tác — cuối kỳ
     * admin đối mặt với hàng chục dòng HOLD và trước đây phải bấm từng dòng một.</p>
     */
    public record BulkApproveRequest(
            @NotEmpty(message = "Select at least 1 line to approve") List<Long> ids
    ) {}

    /** Đánh dấu payout đã chi — bắt buộc chứng từ. */
    public record MarkPayoutPaidRequest(
            @NotBlank String proofUrl,
            String note
    ) {}
}
