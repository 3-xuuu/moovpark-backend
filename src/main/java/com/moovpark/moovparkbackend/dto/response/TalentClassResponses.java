package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakeStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTO cho lớp phụ huynh đăng công khai. Các record công khai ({@link PublicClass}, {@link PublicClassDetail}) KHÔNG
 * có trường tên / SĐT / email phụ huynh, cũng không có địa chỉ chính xác (chỉ tỉnh và quận).
 */
public class TalentClassResponses {

    /** Một dòng trên bảng tin /classes. */
    public record PublicClass(
            Integer id, String slug, String subject, List<String> gradeLevels, List<String> scheduleSlots,
            boolean online, String country, String province, String district,
            Integer feeAmount, SalaryUnit feeUnit, String feeCurrency, LocalDateTime publishedAt) {}

    /** Trang chi tiết: thêm ghi chú (đã qua bộ lọc, không có liên hệ) và hạn. */
    public record PublicClassDetail(
            Integer id, String slug, String subject, List<String> gradeLevels, List<String> scheduleSlots,
            boolean online, String country, String province, String district,
            Integer feeAmount, SalaryUnit feeUnit, String feeCurrency, String note,
            LocalDateTime publishedAt, LocalDateTime expiresAt) {}

    /** Kết quả đăng lớp: không trả token. Link quản lý chỉ đi qua email phụ huynh. */
    public record SubmitResult(boolean success, Integer id, String slug, TalentClassStatus status) {}

    /** Liên hệ phụ huynh — chỉ lộ cho bên được chọn (và cho chính phụ huynh / admin duyệt). */
    public record ParentContact(String name, String phone, String email) {}

    /** Một người nhận lớp, như phụ huynh thấy: tên hiển thị rút gọn + huy hiệu, không có liên hệ. */
    public record TakerView(Integer takeId, TalentClassTakerType takerType, String displayName, boolean verified,
                            TalentClassTakeStatus status, LocalDateTime createdAt) {}

    /** Trang quản lý của phụ huynh (qua token trong link email). */
    public record OwnerView(
            Integer id, String slug, TalentClassStatus status, String subject, List<String> gradeLevels,
            List<String> scheduleSlots, boolean online, String province, String district,
            Integer feeAmount, SalaryUnit feeUnit, String feeCurrency, String note,
            LocalDateTime expiresAt, int maxTakes, String rejectionReason, List<TakerView> takers) {}

    /** Bên nhận lớp bấm "Nhận lớp". jobPostId có với tổ chức (tin nháp điền sẵn), null với gia sư. */
    public record TakeResult(Integer takeId, Integer classId, TalentClassTakeStatus status, Integer jobPostId) {}

    /** Một lượt nhận lớp trong màn của bên nhận. parentContact chỉ có khi status = CHOSEN. */
    public record MyTake(Integer takeId, TalentClassTakeStatus status, Integer jobPostId, LocalDateTime createdAt,
                         TalentClassStatus classStatus, PublicClass clazz, ParentContact parentContact) {}

    /** Một dòng hàng duyệt của admin: thấy cả liên hệ phụ huynh để kiểm tra. */
    public record ModerationItem(
            Integer id, String slug, TalentClassStatus status, String subject, List<String> gradeLevels,
            List<String> scheduleSlots, boolean online, String province, String district,
            Integer feeAmount, SalaryUnit feeUnit, String feeCurrency, String note,
            List<RiskFlag> riskFlags, String rejectionReason,
            LocalDateTime createdAt, LocalDateTime reviewedAt, ParentContact parent) {}
}
