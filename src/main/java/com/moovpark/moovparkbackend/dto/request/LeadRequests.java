package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.util.List;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Mọi giới hạn {@code @Size} dưới đây PHẢI khớp {@code length} của cột tương ứng
 * trong {@link com.moovpark.moovparkbackend.models.Lead}.
 *
 * <p>Không có chúng, một chuỗi dài hơn cột sẽ đi hết đường validate rồi vỡ ở tầng
 * JDBC thành {@code DataIntegrityViolationException} → 500. Với {@code PublicLeadRequest}
 * thì đó là 500 phát ra từ một endpoint KHÔNG AUTH mà bất kỳ ai biết slug của trường
 * đều gọi được. Chặn ở validate thì client nhận 400 kèm lý do.</p>
 */
public class LeadRequests {

    /** Trần độ dài của các cột text trong `leads`. Xem javadoc class. */
    private static final int MAX_NAME = 255;
    private static final int MAX_PHONE = 50;
    private static final int MAX_EMAIL = 100;
    private static final int MAX_INTERESTS = 255;
    private static final int MAX_VISIT_DATE = 50;
    /** `note` là TEXT (không trần ở DB) — trần ở đây để form public không bơm rác. */
    private static final int MAX_NOTE = 2_000;

    /** Staff nhập tay 1 lead. */
    @Builder
    public record CreateLeadRequest(
            @NotBlank(message = "Parent name is required")
            @Size(max = MAX_NAME, message = "Parent name is too long")
            String parentName,
            @Size(max = MAX_PHONE, message = "Phone number is too long")
            String parentPhone,
            @Email(message = "Invalid email address")
            @Size(max = MAX_EMAIL, message = "Email is too long")
            String parentEmail,
            @Size(max = MAX_NAME, message = "Child name is too long")
            String childName,
            String source,          // LeadSource; null → MANUAL
            @Size(max = MAX_NOTE, message = "Note is too long")
            String note,
            /** Quan tâm gì (khoá học / trại hè). Chuỗi tự do. */
            @Size(max = MAX_INTERESTS, message = "Interests is too long")
            String interests,
            /** Ngày muốn ghé thăm. Chuỗi tự do — xem {@code Lead.preferredVisitDate}. */
            @Size(max = MAX_VISIT_DATE, message = "Preferred visit date is too long")
            String checkInDate,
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
            @Size(max = MAX_NAME, message = "Parent name is too long")
            String parentName,
            @Size(max = MAX_PHONE, message = "Phone number is too long")
            String parentPhone,
            /**
             * Luồng convert dedupe phụ huynh THEO EMAIL. Một chuỗi rác lọt vào đây sẽ
             * thành username của một tài khoản phụ huynh thật. {@code @Email} bỏ qua
             * null và chuỗi rỗng, nên form không bắt buộc điền vẫn qua.
             */
            @Email(message = "Invalid email address")
            @Size(max = MAX_EMAIL, message = "Email is too long")
            String parentEmail,
            @Size(max = MAX_NAME, message = "Child name is too long")
            String childName,
            String source,          // LeadSource; null → WEB_FORM
            @Size(max = MAX_NOTE, message = "Note is too long")
            String note,
            /** Quan tâm gì (khoá học / trại hè). Chuỗi tự do từ form. */
            @Size(max = MAX_INTERESTS, message = "Interests is too long")
            String interests,
            /** Ngày muốn ghé thăm. Chuỗi tự do — xem {@code Lead.preferredVisitDate}. */
            @Size(max = MAX_VISIT_DATE, message = "Preferred visit date is too long")
            String checkInDate,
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
            String website,
            /**
             * Token xác minh người thật từ form web. Webhook ký HMAC không gửi field này.
             * Không bao giờ lưu hay log.
             */
            @Size(max = 2048, message = "Verification token is too long")
            String botToken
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
     * Chuyển lead sang pool của một node vận hành. Chỉ root owner dùng để phân lead
     * từ Center xuống Partner; thao tác luôn gỡ SALES cũ để branch tự claim lại.
     */
    public record RouteRequest(
            @NotNull(message = "partnerId is required")
            Integer partnerId
    ) {}

    /**
     * Dời nhiều lead sang một SALES trong một lượt — công cụ cân tải khi một người
     * ôm quá nhiều. {@code toStaffId = null} nghĩa là trả về pool chưa gán.
     */
    public record BulkAssignRequest(
            @NotEmpty(message = "leadIds must not be empty")
            List<Integer> leadIds,
            Integer toStaffId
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
            Integer parentId,
            /**
             * Ghi danh thẳng vào lớp khi chốt WON: sinh một {@code RegistrationRequest}
             * PENDING để lễ tân/kế toán xác nhận thanh toán ở web quản trị. Rỗng → chỉ
             * chốt WON, ghi danh làm sau. Đòi hỏi có học viên (studentId hoặc createStudent).
             */
            Integer classId,
            /**
             * Bổ khuyết thông tin phụ huynh còn thiếu ngay lúc chốt (lead từ fanpage/hotline
             * hay có mỗi SĐT). Rỗng thì giữ giá trị sẵn trên lead. Được ghi đè vào lead để
             * hồ sơ đầy đủ TRƯỚC khi tạo học viên. Email BẮT BUỘC phải có (lead hoặc đây)
             * mới tạo được tài khoản — username phụ huynh chính là email.
             */
            String parentFullName,
            String parentEmail,
            String parentPhone,
            /**
             * Chi nhánh nhà của học viên mới (UAT 11.3). Chỉ dùng khi lead còn ở pool trụ sở của chuỗi nhiều chi nhánh:
             * lead đã giao cho một chi nhánh thì học viên theo chi nhánh đó, giá trị này bị bỏ qua.
             */
            Integer branchId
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
