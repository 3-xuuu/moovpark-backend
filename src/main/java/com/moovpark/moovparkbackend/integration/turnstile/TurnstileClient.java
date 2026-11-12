package com.moovpark.moovparkbackend.integration.turnstile;

import java.util.List;

/** Provider boundary for Cloudflare Turnstile Siteverify. */
public interface TurnstileClient {

    VerificationResult verify(String token, String remoteIp);

    record VerificationResult(boolean success, String action, String hostname, List<String> errorCodes) {
        public VerificationResult {
            errorCodes = errorCodes == null ? List.of() : List.copyOf(errorCodes);
        }
    }
}
