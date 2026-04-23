package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ConsultationRequests.CreateConsultationRequest;
import com.moovpark.moovparkbackend.dto.request.ConsultationRequests.UpdateConsultationStatusRequest;
import com.moovpark.moovparkbackend.dto.response.ConsultationResponses.ConsultationResponse;
import org.springframework.data.domain.Page;

public interface ConsultationService {
    
    void submitConsultation(String slug, CreateConsultationRequest request);
    
    Page<ConsultationResponse> getConsultations(int partnerId, int page, int size);
    
    void updateConsultationStatus(Integer id, int partnerId, UpdateConsultationStatusRequest request);
}
