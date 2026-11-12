package com.moovpark.moovparkbackend.exceptions;

/** Browser could not prove that a public form submission is legitimate. */
public class BotVerificationFailedException extends BusinessException {
    public static final String ERROR_CODE = "BOT_VERIFICATION_FAILED";

    public BotVerificationFailedException() {
        super(ERROR_CODE, "Human verification failed. Please try again.");
    }
}
