package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.CreateFranchiseInquiryRequest;
import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.UpdateFranchiseInquiryStatusRequest;
import com.moovpark.moovparkbackend.dto.response.FranchiseInquiryResponses.FranchiseInquiryResponse;
import org.springframework.data.domain.Page;

public interface FranchiseInquiryService {

    /**
     * Lưu lead, trả về URL tài liệu "Franchise Guide" nếu partner có cấu hình
     * (null nếu không). Gate: URL chỉ phát ra SAU khi bắt được thông tin khách.
     */
    String submitInquiry(String slug, CreateFranchiseInquiryRequest request);

    /** URL cẩm nang của partner (null nếu chưa cấu hình). Dùng khi lead trùng được bỏ qua mà khách vẫn cần tải. */
    String guideUrl(String slug);

    Page<FranchiseInquiryResponse> getInquiries(int partnerId, int page, int size);

    void updateStatus(Integer id, int partnerId, UpdateFranchiseInquiryStatusRequest request);
}
