package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái hoạt động của đối tác.
 * Maps từ .NET: "Pending" / "Approved" / "Rejected" / "Activate"
 */
public enum PartnerStatus {
    PENDING,
    ACTIVATE,
    APPROVED,
    REJECTED,
    SUSPENDED,
    INACTIVE
}
