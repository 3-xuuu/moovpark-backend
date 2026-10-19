package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.LogActivityRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.RouteRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.SetFollowUpRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.IntakeTokenSecret;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.IntakeTokenStatus;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.WorkloadResponse;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.ParentProfileResponse;
import com.moovpark.moovparkbackend.models.User;

import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Phễu tư vấn tuyển sinh.
 *
 * <p>Phạm vi theo {@link CallerContext}: chủ trung tâm thấy cả cây, chủ chi nhánh
 * thấy chi nhánh mình, staff thấy lead được gán cho mình cộng lead chưa gán trong
 * phạm vi (để claim).</p>
 */
public interface LeadService {

    /** @param branchId lọc theo chi nhánh (chỉ có nghĩa với chủ trung tâm); null = không lọc. */
    List<LeadResponse> listLeads(User user, Integer branchId);

    /** Lead chưa ai nhận trong phạm vi caller — nguồn cho cột "Chưa gán". */
    List<LeadResponse> listUnassigned(User user);

    /**
     * Lead của một staff cụ thể. Chỉ chủ sở hữu — đây là công cụ giám sát, không phải
     * cách staff xem lead của đồng nghiệp.
     */
    List<LeadResponse> listLeadsOfStaff(User user, Integer staffId);

    LeadDetailResponse getLead(User user, Integer id);

    /** Draft only. Caller must review/edit before sending through an external channel. */
    JsonNode draftSalesMessage(User user, Integer id, String channel);

    LeadResponse create(User user, CreateLeadRequest request);

    LeadResponse updateStage(User user, Integer id, UpdateStageRequest request);

    /** Chủ sở hữu gán/gỡ SALES phụ trách. */
    LeadResponse assign(User user, Integer id, AssignRequest request);

    /** Root owner chuyển lead sang pool của root/branch khác trong cùng tenant tree. */
    LeadResponse route(User user, Integer id, RouteRequest request);

    /**
     * Tải lead hiện tại của từng SALES + pool chưa gán — chủ sở hữu dùng để cân người
     * quá tải. Số đo là lead CÒN SỐNG đang ôm, không phải cohort tháng.
     */
    WorkloadResponse workload(User user);

    /**
     * Dời nhiều lead sang một SALES (hoặc trả về pool) trong một lượt. Chỉ chủ sở hữu.
     * Trả về các lead đã đổi để client cập nhật tại chỗ.
     */
    List<LeadResponse> bulkAssign(User user, BulkAssignRequest request);

    /** Staff tự nhận lead chưa gán trong phạm vi mình. */
    LeadResponse claim(User user, Integer id);

    /** Chốt WON: snapshot doanh thu + link student (tuỳ chọn). */
    LeadResponse convert(User user, Integer id, ConvertRequest request);

    /**
     * Header mang chữ ký HMAC-SHA256 của webhook intake. Hằng dùng chung giữa
     * controller (kiểm chữ ký) và service (dạy tenant phải đặt header nào) — hai bản
     * sao rời nhau là cách chắc chắn để chúng lệch nhau.
     */
    String SIGNATURE_HEADER = "X-Moovpark-Signature";

    /** Intake public (form/fanpage/Zalo) theo slug tenant — không auth. */
    void submitPublic(String slug, PublicLeadRequest request);

    /**
     * Intake từ webhook fanpage / Zalo / Meta Lead Ads. Khác {@link #submitPublic}: KHÔNG yêu cầu website của tenant đang mở,
     * vì webhook không nằm trên website và đã xác thực bằng chữ ký riêng — website tạm ngưng không được làm mất lead (A1-02).
     */
    void submitFromWebhook(String slug, PublicLeadRequest request);

    /** Như {@link #submitPublic} nhưng trả id lead vừa tạo (đặt lịch học thử công khai cần gắn lượt học thử vào lead đó). */
    Integer submitPublicLead(String slug, PublicLeadRequest request);

    /**
     * Lead mà caller được GHI: cùng luật phạm vi với mọi thao tác ghi lead (owner phủ cả cây, staff chỉ lead gán cho mình,
     * lead của đối tác vận hành chỉ xem). Dùng cho đặt lịch kiểm tra đầu vào / học thử trên lead.
     */
    com.moovpark.moovparkbackend.models.Lead writableLead(User user, Integer id);

    /** Authenticated parent CTA from an approved growth profile. Returns the new CRM lead ID. */
    Integer submitGrowthProfileConsultation(Integer ownerPartnerId, String parentName, String parentPhone,
                                             String parentEmail, String childName, String courseTitle,
                                             Integer profileId);

    /**
     * Intake từ moovpark-ai-service (tool {@code create_lead}). Trùng SĐT tại node trong
     * 7 ngày → CẬP NHẬT lead cũ (append note, mốc hoạt động) thay vì đẻ lead mới.
     */
    com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadResponse submitFromAi(
            com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadRequest request);

    /** Khách chat AI cần người thật → notif SALES + chủ node. Không tạo lead. */
    void requestAiHandoff(com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiHandoffRequest request);

    /** Webhook intake đã bật chưa + đường dẫn để dán vào fanpage/Zalo. Không lộ token. */
    IntakeTokenStatus getIntakeToken(User user);

    /**
     * Sinh token webhook mới (hoặc xoay token cũ). Trả bí mật ĐÚNG MỘT LẦN.
     * Xoay làm token cũ chết ngay — mọi webhook đang dùng nó sẽ ăn 403.
     */
    IntakeTokenSecret rotateIntakeToken(User user);

    /** Tắt webhook intake. Sau lệnh này mọi request kèm chữ ký đều bị từ chối. */
    void revokeIntakeToken(User user);

    /**
     * Ghi một việc đã làm với lead (gọi / Zalo / gặp / ghi chú).
     *
     * <p>Trả về chi tiết lead đã cập nhật thay vì mỗi activity vừa tạo: hành động
     * này có thể tự đẩy stage NEW→CONTACTED và đặt lịch hẹn mới, nên client cần
     * nguyên trạng thái mới chứ không chỉ một dòng nhật ký.</p>
     */
    LeadDetailResponse logActivity(User user, Integer id, LogActivityRequest request);

    /** Đặt / xoá hẹn liên hệ lại. */
    LeadResponse setFollowUp(User user, Integer id, SetFollowUpRequest request);

    /**
     * Lead đến hạn liên hệ (kể cả quá hạn) trong {@code days} ngày tới.
     * Staff thấy lead của mình; chủ sở hữu thấy cả phạm vi.
     */
    List<LeadResponse> listFollowUps(User user, int days);

    /**
     * Lead nguội: còn sống, không ai hẹn liên hệ lại, im lặng quá {@code days} ngày.
     * Đây là chỗ phễu chảy máu âm thầm — không phải lỡ hẹn, mà chưa từng có hẹn.
     */
    List<LeadResponse> listStaleLeads(User user, int days);

    /**
     * Hồ sơ 360° của phụ huynh đứng sau lead: học viên, lớp, hoá đơn, lần hỏi trước.
     * Trả {@code linked = false} khi chưa tìm ra hồ sơ phụ huynh nào.
     */
    ParentProfileResponse parentProfile(User user, Integer id);
}
