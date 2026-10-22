package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;

import java.math.BigDecimal;

public final class EnrollmentChangeResponses {

    private EnrollmentChangeResponses() {}

    /**
     * @param status         trạng thái ghi danh của lớp được nhắc tới (lớp mới khi chuyển lớp)
     * @param sessionBalance số dư buổi của học viên ở lớp đó theo sổ buổi học (âm = nợ buổi)
     * @param movedSessions  số buổi chuyển sang lớp mới; null khi không phải chuyển lớp
     */
    public record EnrollmentChangeResult(Integer studentId, Integer classId, EnrollmentStatus status,
                                         long sessionBalance, Integer movedSessions, Integer transferId,
                                         BigDecimal difference, Integer invoiceId, BigDecimal tuitionCredit, String currencyCode) {
        public EnrollmentChangeResult(Integer studentId, Integer classId, EnrollmentStatus status, long sessionBalance, Integer movedSessions) {
            this(studentId, classId, status, sessionBalance, movedSessions, null, null, null, null, null);
        }
    }

    public record TransferPreview(Integer studentId, Integer fromClassId, Integer toClassId, Integer tuitionPlanId,
                                   int sessions, int paidSessions, BigDecimal sourceValue, BigDecimal targetUnitPrice,
                                   BigDecimal catalogValue, BigDecimal destinationValue, BigDecimal difference,
                                   String currencyCode, String quoteHash) {}

    /**
     * Xem trước nghỉ học. {@code suggestedCredit} chỉ là GỢI Ý theo chính sách (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6):
     * chưa học buổi nào → toàn bộ số đã thu trừ phí xử lý; còn đủ buổi → phần buổi chưa dùng; còn quá ít → 0.
     * {@code remainingValue}: tổng giá trị buổi dư theo FIFO. Khi {@code lotPricingComplete=false}, giá lịch sử
     * chưa đủ bằng chứng hoặc sổ lệch thẻ: số gợi ý bằng 0, không được dùng để hoàn tiền.
     * {@code valuePerSession} là giá bình quân phần trả tiền còn lại, chỉ để hiển thị.
     * {@code suggestedRule} cho biết luật nào đang áp (BEFORE_START, UNUSED_SESSIONS, TOO_LATE, NOTHING_PAID).
     */
    public record WithdrawPreview(Integer studentId, Integer classId, String className,
                                  int totalSessions, int usedSessions, int remainingSessions,
                                  BigDecimal paidAmount, BigDecimal valuePerSession, BigDecimal suggestedCredit,
                                  String suggestedRule, EnrollmentStatus enrollmentStatus, BigDecimal remainingValue,
                                  String currencyCode, boolean lotPricingComplete) {}

    /**
     * Kết quả trung tâm huỷ lớp. {@code failures} là học viên chưa xử lý được (vẫn đang học, chưa bị đụng tới) — sửa nguyên
     * nhân rồi gọi lại, chỉ những học viên còn lại được xử lý.
     * {@code completed} chỉ đúng khi không còn ghi danh ACTIVE/FROZEN và đơn mở. Các bộ đếm pending đọc lại từ DB,
     * không suy ra từ danh sách lỗi của lần gọi hiện tại; {@code closedAt} của lớp giữ null khi còn việc cần xử lý.
     */
    public record ClassCancelResult(Integer classId, String className, int studentsExited, int studentsCredited,
                                    BigDecimal totalCredited, int openOrdersCancelled, int sessionsCancelled,
                                    java.util.List<ClassCancelFailure> failures,boolean completed,long studentsPending,
                                    long openOrdersPending,java.time.LocalDateTime cancellationStartedAt) {}

    public record ClassCancelFailure(Integer studentId, String message) {}

    public record ClassCancellationStatus(Integer classId,java.time.LocalDateTime startedAt,String reason,boolean completed,
                                           long studentsPending,long openOrdersPending) {}

    /** Học viên đang bảo lưu cần nhân viên xử lý: {@code daysLeft} < 0 là đã quá hạn. */
    public record FrozenEnrollmentItem(Integer studentId, String studentName, Integer classId, String className,
                                       java.time.LocalDate frozenUntil, long daysLeft, String reason) {}

    /** Kết quả rút lớp. {@code amountReturned} = số tiền thực trả lại (0 với NO_REFUND). */
    public record ExitResult(Integer exitId, Integer studentId, Integer classId, String outcome,
                             BigDecimal amountReturned, int forfeitedSessions) {}
}
