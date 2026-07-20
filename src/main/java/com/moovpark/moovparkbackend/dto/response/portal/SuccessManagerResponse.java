package com.moovpark.moovparkbackend.dto.response.portal;

public record SuccessManagerResponse(
        String name,
        String email,
        String phone,
        String avatarUrl,
        int slaResponseHours,
        /** true nếu chưa gán CSM riêng — đang hiện đội hỗ trợ chung mặc định. */
        boolean isFallback
) {}
