package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.*;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * PartnerService — Business logic cho Partner Aggregate Root.
 * Trả về DTO, KHÔNG trả entity.
 */
public interface PartnerService {

    // --- Registration ---

    RegistrationResult register(RegisterWithFileRequest request);

    RegistrationResult createPartnerAccount(RegisterRequest request);

    /**
     * Nâng một tổ chức Talent Lite lên tenant MoovOS, GIỮ NGUYÊN partner id (tin, hồ sơ, ví Credits không di chuyển): tạo chủ sở
     * hữu (User CENTER, mật khẩu tạm gửi qua email sau commit), gắn {@code partners.user_id}, gói Trial chuẩn của trung tâm
     * mới, chi nhánh đầu tiên, đổi {@code tenant_kind} sang MOOVOS. Giữ luật Talent của Lite tới khi có add-on (V178).
     * Người gọi (TalentEmployerUpgradeService) đã kiểm tra email chưa thuộc User nào.
     */
    RegistrationResult upgradeTalentLiteToCenter(Integer partnerId, String ownerName);

    // --- Hierarchy ---

    SubPartnerCreated addSubPartner(AddPartnerRequest request, Integer parentPartnerId);

    List<PartnerSummary> findSiblingPartners(Integer parentId, Integer excludePartnerId);

    List<PartnerSummary> findChildPartners(Integer parentId);

    List<ChildPartnerSummary> getChildPartnersWithStats(Integer parentId);

    /**
     * Branch delegation (Phase 2): root cập nhật tập capability uỷ quyền cho 1 zone con.
     * @param parentId root đang thao tác (từ path) — dùng guard quan hệ cha-con.
     * @param zoneId chi nhánh con cần set quyền.
     * @return danh sách tên capability đã lưu.
     */
    List<String> updateDelegatedCapabilities(
            Integer parentId, Integer zoneId,
            List<com.moovpark.moovparkbackend.models.enums.DelegatedCapability> capabilities);

    /**
     * P3 (§10): root dat % hoa hong cho 1 chi nhanh con. Guard quan he cha-con qua
     * existsByIdAndParentId. Doi ty le KHONG lam sai so ky da qua — moi dong
     * revenue_ledger snapshot ty le tai thoi diem ghi so.
     *
     * @param percent 0..100 (7.50 = 7,5%)
     */
    void updateBranchCommission(Integer parentId, Integer zoneId, java.math.BigDecimal percent);

    /**
     * P4.2 (§11.2): root đổi người vận hành của 1 chi nhánh/khu con. Chuyển sang
     * {@code THIRD_PARTY} thì bật luôn các công tắc nhân sự/giáo viên/lương
     * ({@link com.moovpark.moovparkbackend.models.enums.DelegatedCapability#thirdPartyLocked()});
     * chuyển về {@code ROOT} thì giữ nguyên công tắc, root tự tắt nếu muốn.
     */
    void updateBranchOperator(Integer parentId, Integer zoneId,
                              com.moovpark.moovparkbackend.models.enums.OperatedBy operatedBy);

    /**
     * Branch map: root dat toa do dia ly cho 1 chi nhanh con (de pin tren Leaflet).
     * Guard quan he cha-con qua existsByIdAndParentId.
     */
    void updateBranchGeo(Integer parentId, Integer zoneId, Double latitude, Double longitude,
                         String mapAddress, String province, String district);

    // --- CRUD ---

    PartnerDetail findById(Integer partnerId);

    PartnerDetail findByUserId(Integer userId);

    PartnerDetail updateProfile(Integer partnerId, UpdateProfileRequest request,
                                MultipartFile avatar, MultipartFile cover, MultipartFile image);

    boolean isProfileCompleted(Integer partnerId);

    // --- Status ---

    StatusUpdated updateStatus(Integer partnerId, String newStatus);

    // --- Query ---

    List<PartnerSummary> findActiveNonTrialPartners();

    // --- System Admin: Centers ---

    List<CenterSystemSummary> getSystemCenters();

    CenterSystemDetail getSystemCenterDetail(Integer centerId);

    StatusUpdated updateCenterSystemStatus(Integer centerId, String status);

    // --- System Admin: Partners ---

    List<PartnerSystemSummary> getSystemPartners();

    PartnerSystemDetail getSystemPartnerDetail(Integer partnerId);

    PartnerSystemOverview getSystemPartnerOverview();

    // --- System Admin: Complexes ---

    List<ComplexSystemSummary> getSystemComplexes();

    ComplexSystemOverview getSystemComplexOverview();

    RegistrationResult createComplex(RegisterRequest request);

    /**
     * System Admin tạo CENTER với gói Hyper License.
     * WHY tách khỏi register()? -> Center thường tự đăng ký = Trial; Hyper License
     * KHÔNG bán qua subscription page, chỉ admin cấp tay (liên hệ). Force plan +
     * full access, bỏ trial/expiry.
     */
    RegistrationResult createCenter(RegisterRequest request);
}

