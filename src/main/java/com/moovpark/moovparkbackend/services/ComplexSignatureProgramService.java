package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.CreateSignatureProgramRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.ReorderRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.UpdateSignatureProgramRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.AdminSignatureProgramResponse;

import java.util.List;

/**
 * ComplexSignatureProgramService — CRUD signature programs cho Complex admin.
 *
 * WHY mỗi method nhận authUserId?
 * -> Server resolve partnerId từ user → bảo đảm ownership, chặn IDOR.
 *    Không bao giờ tin partnerId từ client (kể cả URL path) khi write.
 */
public interface ComplexSignatureProgramService {

    /** Admin list — tất cả programs (cả unpublished) của Complex đang đăng nhập. */
    List<AdminSignatureProgramResponse> listByAuthUser(Integer authUserId);

    AdminSignatureProgramResponse create(Integer authUserId, CreateSignatureProgramRequest req);

    AdminSignatureProgramResponse update(Integer authUserId, Integer id, UpdateSignatureProgramRequest req);

    void delete(Integer authUserId, Integer id);

    /** Bulk sắp xếp displayOrder. */
    void reorder(Integer authUserId, ReorderRequest req);
}
