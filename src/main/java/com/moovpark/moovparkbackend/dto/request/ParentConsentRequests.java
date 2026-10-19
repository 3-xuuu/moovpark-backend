package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class ParentConsentRequests {
    private ParentConsentRequests() {}

    /** Phụ huynh tự đặt đồng ý trên app / website. Chỉ gửi các mục đích muốn đổi. */
    public record SelfRecord(@NotEmpty Map<ConsentPurpose, Boolean> consents, @Size(max = 32) String noticeVersion) {}

    /** Nhân viên nhập hộ. {@code source}: PAPER (phiếu giấy đã ký) hoặc STAFF (phụ huynh nói trực tiếp). */
    public record StaffRecord(@NotEmpty Map<ConsentPurpose, Boolean> consents, String source, @Size(max = 32) String noticeVersion) {}
}
