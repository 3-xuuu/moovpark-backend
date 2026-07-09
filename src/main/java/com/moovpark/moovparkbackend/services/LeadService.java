package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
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
}
