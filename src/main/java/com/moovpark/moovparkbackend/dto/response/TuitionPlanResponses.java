package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;

import java.math.BigDecimal;

public class TuitionPlanResponses {

    public record TuitionPlanSummary(
            Integer id,
            Integer partnerId,
            String name,
            TuitionChargeType chargeType,
            Integer sessions,
            BigDecimal price,
            BigDecimal pricePerSession,
            String currencyCode,
            Integer dueDays,
            String effectiveFrom,
            String effectiveTo,
            boolean active,
            /** Hiện trên website công khai của trung tâm (V17). */
            boolean showOnWebsite
    ) {}

    /**
     * Giá trị mặc định cho form tạo gói học phí.
     *
     * <p><b>WHY server trả chứ không để FE tự suy từ country?</b> FE chỉ có
     * {@code detectCountryCodeISO()} — đoán theo trình duyệt/múi giờ của NGƯỜI ĐANG
     * NGỒI GÕ, không phải quốc gia của trung tâm. Nhân viên của một center Singapore
     * làm việc từ Việt Nam sẽ nhận VND, và mặc định sai ở form giá là thứ rất dễ bấm
     * Lưu mà không để ý.</p>
     *
     * @param countryCode   ISO 3166-1 alpha-2 của center (null nếu chưa khai)
     * @param currencyCode  đồng tiền gợi ý — form vẫn cho đổi tay, đây chỉ là mặc định
     */
    public record TuitionPlanDefaults(
            String countryCode,
            String currencyCode
    ) {}

    /** 1 dòng trong "danh sách gói đã gắn vào lớp X" — admin xem giá thật sẽ thu. */
    public record ClassTuitionPlanSummary(
            Integer classId,
            Integer tuitionPlanId,
            String planName,
            TuitionChargeType chargeType,
            String currencyCode,
            BigDecimal priceOverride,
            /** Override thắng nếu có, không thì {@code TuitionPlan.resolveAmount(class.numberOfSessions)}. */
            BigDecimal resolvedAmount
    ) {}
}
