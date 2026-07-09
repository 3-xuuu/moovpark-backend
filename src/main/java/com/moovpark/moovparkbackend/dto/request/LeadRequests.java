package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class LeadRequests {

    /** Staff nhập tay 1 lead. */
    @Builder
    public record CreateLeadRequest(
            @NotBlank(message = "Parent name is required")
            String parentName,
            String parentPhone,
            String parentEmail,
            String childName,
            String source,          // LeadSource; null → MANUAL
            String note,
            BigDecimal expectedValue,
            /** Gán ngay cho SALES (staffId). Null → tự gán người tạo nếu là SALES. */
            Integer assignedStaffId,
            /**
             * Node sở hữu lead. Null → node của người tạo. Cho phép người ở root
             * tạo lead hộ một chi nhánh; service validate phải là chính node đó
             * hoặc một chi nhánh con của nó.
             */
            Integer ownerPartnerId
    ) {}

    /** Public intake (form/fanpage/Zalo) — không auth, không gán SALES. */
    @Builder
    public record PublicLeadRequest(
            @NotBlank(message = "Parent name is required")
            String parentName,
            String parentPhone,
            String parentEmail,
            String childName,
            String source,          // LeadSource; null → WEB_FORM
            String note,
            /**
             * Chi nhánh nhận lead. Null → về node của slug (root). Service validate
             * branch là con trực tiếp của tenant theo slug.
             */
            Integer branchId,
            /**
             * Honeypot. Field này ẩn bằng CSS ở form thật nên người dùng KHÔNG BAO GIỜ
             * điền; bot điền hết mọi input nên sẽ lộ. Có giá trị → bỏ lead im lặng và
             * vẫn trả 200, để bot không học được cách né.
             */
            String website
    ) {}

    /** Kéo-thả đổi stage. */
    public record UpdateStageRequest(
            @NotBlank(message = "Stage is required")
            String stage
    ) {}

    /** Gán / đổi SALES phụ trách (chủ trường). */
    public record AssignRequest(
            Integer staffId
    ) {}

    /**
     * Chốt WON.
     *
     * <p>Ba cách nối lead với học viên, loại trừ nhau:</p>
     * <ul>
     *   <li>{@code studentId} — học viên đã tồn tại, chỉ link.</li>
     *   <li>{@code createStudent = true} — tạo học viên mới từ dữ liệu lead.</li>
     *   <li>Không truyền gì — chỉ đánh dấu WON, ghi danh làm sau.</li>
     * </ul>
     */
    public record ConvertRequest(
            /** Doanh thu snapshot lúc chốt. */
            BigDecimal expectedValue,
            /** Link học viên đã có sẵn. */
            Integer studentId,
            /** Tạo học viên mới từ lead. Bỏ qua nếu đã truyền studentId. */
            Boolean createStudent,
            /** Tên học viên. Rỗng → lấy {@code lead.childName}. */
            String studentFullName,
            LocalDate dateOfBirth,
            /** MALE | FEMALE. Rỗng → MALE (mặc định của entity). */
            String gender,
            /** Dùng phụ huynh có sẵn. Rỗng → dedupe theo email của lead, không có thì tạo mới. */
            Integer parentId
    ) {}

    /**
     * Ghi một việc đã làm với lead (gọi / Zalo / gặp / ghi chú).
     *
     * <p>{@code nextFollowUpAt} gộp chung vào đây có chủ đích: lúc SALES vừa dập máy
     * là lúc duy nhất họ biết chắc bao giờ nên gọi lại. Bắt họ mở thêm một màn nữa
     * để đặt lịch nghĩa là lịch sẽ không bao giờ được đặt.</p>
     */
    @Builder
    public record LogActivityRequest(
            @NotBlank(message = "Activity type is required")
            String type,                  // LeadActivityType
            /** CallOutcome. Chỉ có nghĩa với CALL / MEETING; loại khác bỏ qua. */
            String outcome,
            /** Nội dung tư vấn / tóm tắt cuộc gọi. */
            String content,
            /** Thời lượng cuộc gọi (giây). */
            Integer durationSeconds,
            /** Thời điểm việc thực sự xảy ra. Null → bây giờ. Cho phép ghi bù. */
            LocalDateTime occurredAt,
            /** Đặt luôn lịch liên hệ lại. Null → giữ nguyên lịch cũ trên lead. */
            LocalDateTime nextFollowUpAt
    ) {}

    /** Đặt / xoá lịch liên hệ lại. {@code at} null = xoá lịch. */
    public record SetFollowUpRequest(
            LocalDateTime at
    ) {}
}
