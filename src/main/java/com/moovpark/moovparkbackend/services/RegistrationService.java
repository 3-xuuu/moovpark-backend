package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

public interface RegistrationService {
    RegistrationRequest registerClass(Integer studentId, Integer classId, Integer parentId);
    RegistrationRequest approve(Integer requestId, Integer partnerId);
    RegistrationRequest reject(Integer requestId, Integer partnerId, String reason);
    List<RegistrationRequest> getByPartner(Integer partnerId);
    List<RegistrationRequest> getByStudent(Integer studentId);
    List<Attendance> getSessionsByStudentId(Integer studentId);

}
