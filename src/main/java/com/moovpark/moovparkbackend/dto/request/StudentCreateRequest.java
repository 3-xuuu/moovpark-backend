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
public class StudentCreateRequest {
    private Long id;
    private String fullName;
    private String gt; // Gender mapping "Male"/"Female" or Enum
    private LocalDateTime dateOfBirth;
    private String status;
    private Long parentId;
    private String parentFullName;
    private String parentPhone;
    private String parentEmail;
    private String parentAddress;
    private String userName;
    private String password;
    private List<DescriptionItemDto> descriptions;
}
