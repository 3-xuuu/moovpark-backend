package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái kanban của 1 JobApplication.
 * NEW → SCREENING → INTERVIEW → OFFER → HIRED (terminal) | REJECTED (terminal, từ bất kỳ đâu).
 */
public enum ApplicationStage {
    NEW,
    SCREENING,
    INTERVIEW,
    OFFER,
    HIRED,
    REJECTED;

    public boolean isTerminal() {
        return this == HIRED || this == REJECTED;
    }
}
