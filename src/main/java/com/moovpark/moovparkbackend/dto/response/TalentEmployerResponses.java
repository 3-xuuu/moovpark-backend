package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TalentOrgType;

import java.time.LocalDateTime;

/** Response DTOs cho khu nhà tuyển dụng Talent Lite (/api/talent/employer/**). */
public class TalentEmployerResponses {

    public record AuthResult(String accessToken, Integer partnerId, String orgName) {}

    /** freeActiveLimit: số tin đang chạy (PUBLISHED + PENDING_REVIEW) miễn phí; activeCount: số tin đang chiếm suất. */
    public record Quota(int freeActiveLimit, long activeCount) {}

    public record EmployerProfile(
            Integer partnerId,
            String orgName,
            TalentOrgType orgType,
            String email,
            String phone,
            String address,
            String province,
            String country,
            String taxCode,
            boolean verified,
            LocalDateTime verifiedAt,
            Quota quota
    ) {}
}
