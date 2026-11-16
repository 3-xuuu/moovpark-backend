package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO cho màn "Lớp đang mở" trên app phụ huynh (docs/TUITION_PLAN.md Pha 3).
 *
 * <p><b>WHY DTO riêng, không tái dùng {@code RegistrationResponse.ClassDropdown}?</b>
 * Cái đó phục vụ staff chọn lớp trong form nội bộ — chỉ có id và tên. Phụ huynh cần
 * đủ thứ để QUYẾT ĐỊNH: học phí bao nhiêu, còn chỗ không, đã đăng ký chưa. Nhồi thêm
 * vào DTO của staff sẽ kéo dữ liệu giá vào mọi màn admin không cần tới nó.</p>
 */
public class AppClassResponses {

    /**
     * Một lớp đang mở nhận đăng ký.
     *
     * @param sessions       số buổi của lớp — phụ huynh cần để hiểu giá/buổi thành tiền
     * @param capacity       sĩ số tối đa, null = không giới hạn
     * @param enrolled       số học viên đang học (chưa rút)
     * @param full           đã kín chỗ chưa — tính cả chỗ đang giữ chờ tiền và lời mời còn hạn, không chỉ học viên
     *                       đang học. Tính sẵn ở server để app không phải tự so và làm sai khi capacity null
     * @param alreadyApplied học viên này đã có đơn cho lớp này (bất kể trạng thái) —
     *                       app phải làm mờ nút Đăng ký, vì server sẽ từ chối trùng
     * @param plans          các gói học phí đang gắn vào lớp. RỖNG nghĩa là trung tâm
     *                       chưa niêm yết giá; app vẫn cho đăng ký, học phí sẽ do staff
     *                       chốt sau — KHÔNG được hiểu là miễn phí
     */
    public record OpenClass(
            Integer id,
            String className,
            String note,
            String teacherName,
            Integer sessions,
            Integer capacity,
            long enrolled,
            boolean full,
            boolean alreadyApplied,
            List<ClassPlanPrice> plans,
            /** Đơn hiện tại của học viên cho lớp này (không tính đơn đã huỷ / hết hạn); null nếu chưa có. */
            Integer registrationId,
            /** PENDING / PAID / WAITLISTED / CONFIRMED — app dùng để hiện đúng nút (chờ duyệt, chờ trả tiền, hàng chờ, nhận chỗ…). */
            String registrationStatus,
            /** Hạn nhận chỗ khi đơn đang chờ và đã được mời (WAITLISTED có lời mời); null nếu chưa được mời. */
            java.time.LocalDateTime offerExpiresAt,
            /** Hạn giữ chỗ chờ tiền khi đơn ở PAID; null nếu không hết hạn. */
            java.time.LocalDateTime holdExpiresAt,
            /** TC-B-08: vị trí trong hàng chờ (1 = người kế tiếp được mời) khi đơn WAITLISTED chưa có lời mời; null nếu không. */
            Integer waitlistPosition
    ) {}

    /**
     * Giá của một gói gắn vào lớp.
     *
     * @param amount giá THẬT SỰ sẽ thu: {@code priceOverride} của lớp nếu có, không thì
     *               {@code TuitionPlan.resolveAmount(class.numberOfSessions)}. Null khi
     *               gói tính theo buổi mà cả gói lẫn lớp đều chưa khai số buổi.
     */
    public record ClassPlanPrice(
            Integer tuitionPlanId,
            String planName,
            String chargeType,
            BigDecimal amount,
            String currencyCode
    ) {}
}
