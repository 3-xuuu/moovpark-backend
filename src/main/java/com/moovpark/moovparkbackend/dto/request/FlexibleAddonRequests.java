package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class FlexibleAddonRequests {
    private FlexibleAddonRequests() {}

    /** Explicit opt-in is required before the free Talent period starts. */
    public record ActivateTalentTrialRequest(
            @AssertTrue(message = "You must accept the renewal pricing before starting the Talent trial")
            Boolean renewalTermsAccepted,
            @NotBlank @Size(max = 40) String termsVersion
    ) {}
}
