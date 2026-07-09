package com.moovpark.moovparkbackend.exceptions;

/** Caller gửi quá nhanh. Map ra 429 Too Many Requests. */
public class RateLimitedException extends RuntimeException {
    public RateLimitedException(String message) {
        super(message);
    }
}
