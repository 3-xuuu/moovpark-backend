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
 * Sales lead pipeline. SALES sees only leads assigned to them; the school
 * owner (Partner owner) sees every lead in the tenant (root + zones).
 */
public interface LeadService {

    List<LeadResponse> listLeads(User user);

    LeadDetailResponse getLead(User user, Integer id);

    LeadResponse create(User user, CreateLeadRequest request);

    LeadResponse updateStage(User user, Integer id, UpdateStageRequest request);

    /** Chủ trường gán/đổi SALES phụ trách. */
    LeadResponse assign(User user, Integer id, AssignRequest request);

    /** Chốt WON: set stage=WON + snapshot doanh thu + link student (tuỳ chọn). */
    LeadResponse convert(User user, Integer id, ConvertRequest request);

    /** Public intake (form/fanpage/Zalo) theo slug tenant — không auth. */
    void submitPublic(String slug, PublicLeadRequest request);
}
