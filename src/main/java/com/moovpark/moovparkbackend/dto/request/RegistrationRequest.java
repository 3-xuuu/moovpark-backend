package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationRequest {
    private Long id;
    private Long studentId;
    private Long classId;
    private Long parentId;
    private Long partnerId;

    @Builder.Default
    private LocalDateTime requestedAt = LocalDateTime.now();
    
    @Builder.Default
    private RegistrationStatus status = RegistrationStatus.PENDING;
    
    private LocalDateTime paidAt;
    private LocalDateTime confirmedAt;
    private String note;
}
