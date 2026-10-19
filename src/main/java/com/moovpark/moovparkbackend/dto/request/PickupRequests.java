package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PickupRequests {
    private PickupRequests() {}

    public record PersonRequest(
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Size(max = 40) String relationship,
            @Size(max = 40) String phone,
            @Size(max = 500) String photoUrl) {}

    public record RestrictionRequest(@Size(max = 2000) String note) {}

    /**
     * Ghi nhận đón về. Có {@code personId}: người trong danh sách. Không có: người ngoài danh sách — cần
     * {@code pickedUpByName} và {@code note} ghi lý do (vd. đã gọi xác nhận với phụ huynh).
     */
    public record RecordRequest(
            @NotNull Integer studentId,
            Integer scheduleId,
            Integer classId,
            Integer personId,
            @Size(max = 160) String pickedUpByName,
            @Size(max = 40) String relationship,
            @Size(max = 500) String note) {}
}
