package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.assessment.SignatureInk;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Ký hợp đồng ngay trên web. */
public final class SigningRequests {

    private SigningRequests() {}

    public record Sign(@NotNull @Pattern(regexp = "\\d{6}") String code, @NotNull SignatureInk signature,
                       @AssertTrue boolean agreed) {}

    public record Countersign(@NotNull SignatureInk signature) {}
}
