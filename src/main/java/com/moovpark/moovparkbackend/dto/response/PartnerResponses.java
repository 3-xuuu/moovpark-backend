package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.PassConfig;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Partner module.
 * WHY: Entity TUYỆT ĐỐI không được leak ra Controller — mọi response đều qua record này.
 */
public class PartnerResponses {

    /** Summary nhẹ — dùng cho danh sách, siblings, search results. */
    public record PartnerSummary(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            String country,
            PartnerType type,
            PartnerStatus status,
            String avatarUrl,
            String introduction,
            String planName,
            LocalDateTime createdAt
    ) {}

    /** Detail đầy đủ — dùng cho GET /partners/{id}, profile view. */
    public record PartnerDetail(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            PartnerType type,
            PartnerStatus status,
            String avatarUrl,
            String coverUrl,
            String introduction,
            String image,
            String country,
            boolean verified,
            Boolean trial,
            LocalDateTime trialStartDate,
            LocalDateTime trialEndDate,
            String planName,
            LocalDateTime subscriptionExpiry,
            Integer parentId,
            List<BankAccount> bankAccounts,
            List<PassConfig> passConfigs,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    /** Kết quả đăng ký tài khoản Partner. */
    public record RegistrationResult(
            String userId,
            Integer partnerId
    ) {}

    /** Kết quả thêm sub-partner. */
    public record SubPartnerCreated(
            Integer partnerId,
            String name,
            String email
    ) {}

    /** Kết quả cập nhật status. */
    public record StatusUpdated(
            Integer partnerId,
            PartnerStatus status
    ) {}

    // --- System Admin DTOs ---

    public record CenterSystemSummary(
            Integer id,
            String name,
            String email,
            String phone,
            String status,
            String avatarUrl,
            String planName,
            long subPartnerCount,
            String createdAt
    ) {}

    public record SubPartnerSystemSummary(
            Integer id,
            String name,
            String email,
            String phone,
            String status,
            String address,
            String createdAt
    ) {}

    public record CenterSystemDetail(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            String status,
            String avatarUrl,
            String planName,
            List<SubPartnerSystemSummary> subPartners
    ) {}

    // --- System Admin: Partners ---

    /**
     * WHY: System Admin nhìn PARTNER-type system-wide.
     * Kèm centerName (resolve từ parentId), studentCount, teacherCount
     * → hiển thị trên DataTable không cần thêm API call.
     */
    public record PartnerSystemSummary(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            String status,
            String avatarUrl,
            String planName,
            String centerName,
            long studentCount,
            long teacherCount,
            long keyCount,
            String createdAt
    ) {}

    public record PartnerSystemDetail(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            String status,
            String avatarUrl,
            String coverUrl,
            String introduction,
            String planName,
            String centerName,
            Integer centerId,
            boolean verified,
            Boolean trial,
            String trialStartDate,
            String trialEndDate,
            String subscriptionExpiry,
            long studentCount,
            long teacherCount,
            long keyCount,
            String createdAt
    ) {}

    /** WHY: Aggregate summary cho KPI cards trên Partners page. */
    public record PartnerSystemOverview(
            long totalPartners,
            long activePartners,
            long pendingPartners,
            long suspendedPartners,
            long totalStudents,
            long totalRevenue
    ) {}

    /** WHY: Center Admin nhìn CHILD PARTNERS của mình. */
    public record ChildPartnerSummary(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            String status,
            String avatarUrl,
            String planName,
            long studentCount,
            long teacherCount,
            long keyCount,
            /**
             * Branch delegation (Phase 2): tập capability root đã uỷ quyền cho zone này
             * (tên enum: "MANAGE_STAFF"...). Để trang Zones render toggle + lưu lại.
             */
            java.util.List<String> delegatedCapabilities,
            // Branch map: toa do dia ly de pin marker tren Leaflet. Null = chua set.
            Double latitude,
            Double longitude,
            String mapAddress,
            String province,
            String district,
            /**
             * P3 (§10): % doanh thu chi nhánh trả cho root. 0 = chi nhánh tự sở hữu, không
             * thu hoa hồng. Trang Chi nhánh cho root sửa; số kỳ đã qua không đổi theo
             * (ledger snapshot tỷ lệ lúc ghi sổ).
             */
            java.math.BigDecimal commissionPercent,
            /**
             * P4.2 (§11.2): "ROOT" (chi nhánh trực thuộc / khu tự vận hành) hoặc "THIRD_PARTY"
             * (chi nhánh nhượng quyền / khu cho thuê).
             */
            String operatedBy,
            String createdAt
    ) {}

    // --- System Admin: Complexes (Hyper Licensing) ---

    /**
     * WHY: System Admin quản lý COMPLEX-type (tổ hợp đa khu vực).
     * Complex khác CENTER ở chỗ nó quản lý "zones" (Game, Education, Dining...)
     * thay vì sub-partners theo mô hình giáo dục.
     */
    public record ComplexSystemSummary(
            Integer id,
            String name,
            String email,
            String phone,
            String address,
            String status,
            String avatarUrl,
            String planName,
            String slogan,
            long subPartnerCount,
            String createdAt,
            String complexModel
    ) {}

    /** WHY: KPI overview cho Complex management page. */
    public record ComplexSystemOverview(
            long totalComplexes,
            long activeComplexes,
            long pendingComplexes,
            long suspendedComplexes
    ) {}
}
