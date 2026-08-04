package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.time.LocalDateTime;

/**
 * Response DTOs cho Staff module.
 */
public class StaffResponses {

    public record StaffSummary(
            Integer id,
            Integer userId,
            String fullName,
            String email,
            String phone,
            StaffRole role,
            String position,
            /** Chức danh (khối/nghề) — null = chưa gán taxonomy. FE join với /api/public/job-categories để lấy tên/khối. */
            Integer jobCategoryId,
            boolean active,
            /**
             * Chi nhánh nhân viên trực thuộc (= staff.partnerId).
             * Bằng rootId → nhân viên toàn chuỗi; bằng zoneId con → nhân viên chi nhánh.
             * FE so với partnerId của admin để render nhãn "Toàn chuỗi" vs tên chi nhánh.
             */
            Integer branchId,
            String branchName,
            LocalDateTime createdAt
    ) {}
}
