package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái SLA phản hồi của một khách.
 *
 * <p>{@code NONE}: chưa có nghĩa vụ phản hồi (chưa gán người phụ trách). {@code RUNNING}: đang đếm giờ làm việc.
 * {@code MET}: đã phản hồi trước hạn. {@code BREACHED}: quá hạn, job đã ghi nhận hoặc phản hồi đến sau hạn.</p>
 */
public enum CrmSlaStatus {
    NONE,
    RUNNING,
    MET,
    BREACHED
}
