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
                                         long sessionBalance, Integer movedSessions) {}

    /**
     * Xem trước nghỉ học. {@code suggestedCredit} chỉ là GỢI Ý = số buổi còn lại × (tiền đã thu ÷ tổng số buổi), làm tròn
     * xuống; nhân viên quyết định hoàn / đổi tín dụng / không hoàn theo chính sách của trung tâm.
     */
    public record WithdrawPreview(Integer studentId, Integer classId, String className,
                                  int totalSessions, int usedSessions, int remainingSessions,
                                  BigDecimal paidAmount, BigDecimal valuePerSession, BigDecimal suggestedCredit,
                                  EnrollmentStatus enrollmentStatus) {}
}
