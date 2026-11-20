package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.util.List;

/**
 * DTOs cho Kidsmoov operations (Teacher, Schedule, Attendance, etc.)
 */
public class KidsmoovRequests {

    // ── Teacher apply vào Partner ──
    public record TeacherApplyRequest(
            @NotNull @Min(1) Integer teacherId,
            @NotNull @Min(1) Integer partnerId
    ) {}

    // ── Teacher accept/reject invitation ──
    public record TeacherRequestAction(
            @NotNull Integer id,
            @NotNull @Min(1) Integer teacherId,
            @NotNull @Min(1) Integer partnerId
    ) {}

    // ── Tạo lịch học cho 1 buổi (lịch đơn — học bù / phụ đạo) ──
    // WHY courseId NotNull: buổi học PHẢI gắn 1 course để biết đang dạy chương trình nào.
    // WHY teacherId OPTIONAL (override): GV mặc định derive từ class.teacherId (chủ nhiệm).
    //   Buổi đơn là học bù/phụ đạo → cho phép truyền teacherId để phân công GV DẠY THAY.
    //   null → BE dùng GV chủ nhiệm của lớp.
    // WHY lessonIds nullable (optional): admin chọn (các) lesson/giáo án cho buổi học để
    //   phụ huynh + giáo viên biết buổi đó dạy nội dung gì. Cho phép null/empty vì có buổi
    //   chưa chốt giáo án — không ép buộc, tránh block create flow.
    public record CreateScheduleRequest(
            Integer teacherId,
            @NotNull Integer classId,
            @NotNull Integer courseId,
            @NotNull Integer partnerId,
            @NotNull LocalDate date,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            List<Integer> lessonIds
    ) {}

    // ── Tạo lịch lặp theo tuần ──
    // WHY KHÔNG còn teacherId cấp request: GV được derive/chỉ định theo TỪNG item.
    //   Nhờ vậy 1 form có thể xếp nhiều lớp do nhiều GV khác nhau dạy — điều mô hình
    //   "1 GV / cả form" cũ không làm được.
    public record CreateWeeklyScheduleRequest(
            @NotNull Integer partnerId,
            @NotNull LocalDate fromDate,
            @NotNull LocalDate toDate,
            @NotNull List<WeeklyItem> items,
            /** true: tạo tới khi mỗi lớp đủ {@code numberOfSessions} (kể cả sau toDate), bỏ ngày nghỉ (A6-05). */
            Boolean untilSessionsComplete
    ) {
        // WHY lessonIds ở cấp item (không phải request): mỗi khung giờ (slot) có thể
        //   dạy course/lesson khác nhau → giáo án phải gắn theo từng item, không gắn chung.
        // WHY teacherId OPTIONAL ở item: cho phép phân công GV dạy RIÊNG từng buổi
        //   (1 lớp nhiều GV dạy — vd T2 cô A, T4 thầy B). null → fallback GV chủ nhiệm
        //   của lớp (resolveTeacherForClass). BE là tầng phán quyết, không tin mù client.
        public record WeeklyItem(
                @NotNull Integer classId,
                @NotNull Integer courseId,
                Integer teacherId,
                @NotNull DayOfWeek dayOfWeek,
                @NotNull LocalTime startTime,
                @NotNull LocalTime endTime,
                List<Integer> lessonIds
        ) {}
    }

    // ── Cập nhật lịch học (1 buổi) ──
    // WHY lessonIds nullable với semantic riêng:
    //   - null  → KHÔNG đụng tới lesson (partial update, giữ nguyên giáo án cũ).
    //   - []    → xoá hết giáo án của buổi.
    //   - [...] → thay thế toàn bộ bằng danh sách mới.
    public record UpdateScheduleRequest(
            Integer teacherId,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            List<Integer> lessonIds,
            /** Dời buổi sang ngày khác (A6-02); null = giữ ngày. */
            LocalDate date
    ) {
        /** Bản cũ không đổi ngày — giữ cho mã gọi hiện có. */
        public UpdateScheduleRequest(Integer teacherId, LocalTime startTime, LocalTime endTime, String status,
                                     List<Integer> lessonIds) {
            this(teacherId, startTime, endTime, status, lessonIds, null);
        }
    }

    // ── Notification gửi OneSignal ──
    public record SendNotificationRequest(
            @NotBlank(message = "Title is required") String title,
            @NotBlank(message = "Message is required") String message,
            String url,
            String type,       // "teacher" | "parent"
            Integer courseId,   // optional: target specific course
            Integer classId,    // optional: target specific class
            Integer branchId    // optional (P4.9): root gửi riêng một chi nhánh; chi nhánh gửi thì BE tự lấy chi nhánh của người gửi
    ) {}

    // ── Điểm danh 1 học sinh ──
    public record AttendanceRequest(
            @NotNull Integer scheduleId,
            @NotNull Integer studentId,
            @NotNull String status,   // "PRESENT" | "ABSENT" | "EXCUSED"
            String note
    ) {}

    /**
     * Điểm danh cả buổi trong 1 request. Thứ tự giữ nguyên: BE lưu tuần tự từng bản ghi,
     * dừng ở bản ghi lỗi đầu tiên — như app gửi từng request trước đây.
     */
    public record AttendanceBulkRequest(
            @jakarta.validation.constraints.NotEmpty
            @jakarta.validation.constraints.Size(max = 500)
            java.util.List<@jakarta.validation.Valid @NotNull AttendanceRequest> records
    ) {}

    // ── Đơn nghỉ phép ──
    public record LeaveRequestSubmit(
            @NotNull Integer scheduleId,
            @NotNull Integer studentId,
            @NotNull Integer parentId,
            @NotBlank String reason
    ) {}

    // ── Đăng ký lớp học ──
    public record ClassRegistrationRequest(
            @NotNull Integer studentId,
            @NotNull Integer classId,
            @NotNull Integer parentId,
            @NotNull Boolean termsAccepted,
            @jakarta.validation.constraints.NotBlank String termsVersion,
            /** Tuỳ chọn: phụ huynh tick đồng ý nhận tin ưu đãi / mời quay lại lúc đăng ký (null = không đổi lựa chọn đã có). */
            Boolean marketingConsent,
            /** Tuỳ chọn (A13-01): đồng ý cho AI đọc dữ liệu học tập của bé; null = không đổi lựa chọn đã có. */
            Boolean aiProcessingConsent,
            /** Tuỳ chọn (A13-01): đồng ý công bố hình ảnh / tên bé; null = không đổi lựa chọn đã có. */
            Boolean imagePublicationConsent
    ) {}

    // ── Cập nhật thông tin Parent (mobile) ──
    // WHY nullable fields: cho phép partial-update (PATCH-like) dù đang dùng PUT,
    //      tránh force client phải gửi lại toàn bộ payload.
    public record UpdateParentRequest(
            String fullName,
            String phone,
            @jakarta.validation.constraints.Email(message = "Email is not valid")
            @jakarta.validation.constraints.Size(max = 255) String email,
            String address,
            /** Ngôn ngữ PH tự chọn ở family-web (vi/en/…) — dùng để AI viết nháp báo cáo đúng ngôn ngữ PH đọc. */
            String preferredLang
    ) {}
}
