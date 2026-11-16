package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.Validation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Retest production 16/11, J-293: tạo giáo viên với email không hợp lệ phải bị 400. */
class CreateTeacherRequestValidationTest {

    private static CreateTeacherRequest withEmail(String email) {
        return new CreateTeacherRequest("Nguyen A", email, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("J-293: email thiếu @ bị từ chối, email đúng được nhận")
    void rejectsMalformedEmail() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(withEmail("not-an-email"))).isNotEmpty();
            assertThat(validator.validate(withEmail("teacher@example.com"))).isEmpty();
        }
    }
}
