package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class RenewalOfferRequests {
    private RenewalOfferRequests() {}

    public record OfferRequest(@NotNull Integer studentId, @NotNull Integer fromClassId, @NotNull Integer toClassId,
                               @Size(max = 500) String note) {}

    public record CreateRequest(@NotEmpty @Size(max = 200) List<@Valid OfferRequest> offers) {}

    /** Cùng cặp trường với đăng ký thường: bắt buộc đồng ý đúng phiên bản điều khoản của lớp đích. */
    public record AcceptRequest(Boolean termsAccepted, String termsVersion) {}

    public record DeclineRequest(@Size(max = 500) String reason) {}
}
