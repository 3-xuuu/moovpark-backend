package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.GenerateFormData;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.RegistrationRequestDetail;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.StudentListItem;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;

import java.util.List;

public interface ReceptionService {
    
    // Students management
    List<StudentListItem> searchStudents(Integer partnerId, String searchTerm);
    Student createStudent(Integer partnerId, StudentCreateRequest request);
    
    // MoovPass management
    GenerateFormData getGenerateFormData(Integer partnerId);
    String generateMoovPassKey(Integer partnerId, GenerateMoovPassRequest request);
    
    // Registration requests (reception context)
    List<RegistrationRequestDetail> listRegistrationRequests(Integer partnerId);
    RegistrationRequestDetail getRequestDetail(Integer requestId, Integer partnerId);
    void saveRequest(Integer partnerId, RegistrationRequest request);
    void deleteRequest(Integer requestId, Integer partnerId);
    
    // Schedules
    // Using existing ScheduleService for view-schedule logic
}
