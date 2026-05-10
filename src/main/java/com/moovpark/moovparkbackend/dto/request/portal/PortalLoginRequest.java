package com.moovpark.moovparkbackend.dto.request.portal;

import jakarta.validation.constraints.NotBlank;

public record PortalLoginRequest(
        @NotBlank(message = "Email is required")
        String email,

        @NotBlank(message = "Password is required")
        String password,

        Boolean rememberMe
) {}
