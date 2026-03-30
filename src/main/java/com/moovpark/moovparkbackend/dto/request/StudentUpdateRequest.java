package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.DescriptionItemDto;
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
public class StudentUpdateRequest {
    private Long id;
    private String fullName;
    private String gt;
    private LocalDateTime dateOfBirth;
    private List<Long> classIds;
    private String status;
    private Long parentId;
    private String parentFullName;
    private String parentPhone;
    private String parentEmail;
    private String parentAddress;
    private List<DescriptionItemDto> descriptions;
}
