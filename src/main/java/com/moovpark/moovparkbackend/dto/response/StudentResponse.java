package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Student module. Entity NEVER leaks ra controller. */
public class StudentResponse {

    public record ParentSummary(
            Integer id,
            String fullName,
            String phone,
            String email
    ) {}

    /** Danh sách học sinh — kèm parent info + class info. */
    public record StudentSummary(
            Integer id,
            String fullName,
            LocalDate dateOfBirth,
            String status,
            boolean isWithdrawn,
            String classNames,
            List<Integer> classIds,
            List<Integer> withdrawnClassIds,
            String parentFullName,
            String parentPhone,
            String parentEmail,
            /** Branch delegation (P5): center nhà của HS (null = cấp chuỗi). */
            Integer branchId,
            /**
             * Caller có quyền sửa HS này không. Với zone: true = HS "nhà"
             * (branch_id = zone); false = HS "khách" (đang học lớp zone nhưng nhà ở
             * zone khác) → read-only. Với root: luôn true.
             */
            boolean editable,
            List<ClassInfo> classes
    ) {}

    public record ClassInfo(
            Integer classId,
            String className,
            boolean isWithdrawn,
            /** ACTIVE / FROZEN / WITHDRAWN. isWithdrawn = true cho cả FROZEN (đã nhả chỗ). */
            String enrollmentStatus
    ) {}

    /** Chi tiết 1 học sinh — dùng cho EditStudent GET. */
    public record StudentDetail(
            Integer id,
            String fullName,
            String gender,
            LocalDate dateOfBirth,
            String status,
            Integer parentId,
            String parentFullName,
            String parentPhone,
            String parentEmail,
            String parentAddress,
            List<Integer> classIds,
            /** Branch delegation (P5): center nhà hiện tại (null = cấp chuỗi). Prefill selector khi root sửa. */
            Integer branchId,
            List<DescriptionItem> descriptions,
            /** Phụ huynh đã đồng ý nhận ưu đãi của trung tâm chưa (null khi học viên không có phụ huynh). */
            Boolean parentMarketingConsent
    ) {}

    public record DescriptionItem(
            String title,
            String value
    ) {}
}
