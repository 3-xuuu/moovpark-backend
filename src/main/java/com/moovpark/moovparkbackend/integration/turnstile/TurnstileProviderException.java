package com.moovpark.moovparkbackend.integration.turnstile;

/** Siteverify unavailable or returned an unreadable response. Contains no token or secret. */
public class TurnstileProviderException extends RuntimeException {
    public TurnstileProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    public TurnstileProviderException(String message) {
        super(message);
    }
}
