package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassCreateRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private ClassCreateRequest withCapacity(Integer capacity) {
        return new ClassCreateRequest("Lop A", null, capacity, null, null, null, null, null, null, null);
    }

    /** TC-B-02: sĩ số 0 hoặc âm không hợp lệ. */
    @Test
    void zeroOrNegativeCapacityIsRejected() {
        assertFalse(validator.validate(withCapacity(0)).isEmpty());
        assertFalse(validator.validate(withCapacity(-3)).isEmpty());
    }

    @Test
    void positiveCapacityIsAccepted() {
        assertTrue(validator.validate(withCapacity(12)).isEmpty());
    }
}
