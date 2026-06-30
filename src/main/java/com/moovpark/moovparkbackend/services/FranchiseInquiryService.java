package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.CreateFranchiseInquiryRequest;
import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.UpdateFranchiseInquiryStatusRequest;
import com.moovpark.moovparkbackend.dto.response.FranchiseInquiryResponses.FranchiseInquiryResponse;
import org.springframework.data.domain.Page;

public interface FranchiseInquiryService {

    void submitInquiry(String slug, CreateFranchiseInquiryRequest request);

    Page<FranchiseInquiryResponse> getInquiries(int partnerId, int page, int size);

    void updateStatus(Integer id, int partnerId, UpdateFranchiseInquiryStatusRequest request);
}
