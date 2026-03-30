package com.moovpark.moovparkbackend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentResponse {
    private Long id;
    private String fullName;
    private LocalDateTime dateOfBirth;
    private List<Long> withdrawnClassIds;
    private boolean isWithdrawn;
    private String classes;
    private List<Long> classIds;
    private String className;
    private String status;
    private String parentFullName;
    private String parentPhone;
    private String parentEmail;
    private List<ClassSimplifiedResponse> classList;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClassSimplifiedResponse {
        private Long classId;
        private String className;
        private boolean isWithdrawn;
    }
}
