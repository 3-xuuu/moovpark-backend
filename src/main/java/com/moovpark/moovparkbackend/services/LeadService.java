package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.LogActivityRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.SetFollowUpRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.ParentProfileResponse;
import com.moovpark.moovparkbackend.models.User;

import java.util.List;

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

    LeadResponse create(User user, CreateLeadRequest request);

    LeadResponse updateStage(User user, Integer id, UpdateStageRequest request);

    /** Chủ sở hữu gán/gỡ SALES phụ trách. */
    LeadResponse assign(User user, Integer id, AssignRequest request);

    /** Staff tự nhận lead chưa gán trong phạm vi mình. */
    LeadResponse claim(User user, Integer id);

    /** Chốt WON: snapshot doanh thu + link student (tuỳ chọn). */
    LeadResponse convert(User user, Integer id, ConvertRequest request);

    /** Intake public (form/fanpage/Zalo) theo slug tenant — không auth. */
    void submitPublic(String slug, PublicLeadRequest request);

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
