package com.moovpark.moovparkbackend.exceptions;

/** Human-verification provider could not answer within the configured boundary. */
public class BotVerificationUnavailableException extends RuntimeException {
    public static final String ERROR_CODE = "BOT_VERIFICATION_UNAVAILABLE";

    public BotVerificationUnavailableException() {
        super("Human verification is temporarily unavailable. Please try again.");
    }
}
