package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.*;

public class TalentParentRequests {
    public record Submit(
        @NotBlank @Size(max=150) String parentName,
        @NotBlank @Size(max=50) String parentPhone,
        @Email @Size(max=100) String parentEmail,
        @NotBlank @Size(max=120) String subject,
        @NotBlank @Size(max=80) String gradeLevel,
        @NotBlank @Size(max=200) String schedule,
        @NotBlank @Size(max=300) String location,
        @NotBlank @Size(max=120) String budget,
        @Size(max=1000) String note,
        @AssertTrue boolean consent,
        @Size(max=200) String website,
        @Size(max=4096) String botToken
    ) {}
}
