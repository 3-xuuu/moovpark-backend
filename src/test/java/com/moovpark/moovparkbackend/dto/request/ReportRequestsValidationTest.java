package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CriterionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SaveReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionInput;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ReportRequestsValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private SaveReportTemplateRequest withSections(List<SectionInput> sections) {
        return new SaveReportTemplateRequest("Title", null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, sections);
    }

    @Test
    void blankSectionHeadingIsRejected() {
        var request = withSections(List.of(new SectionInput("", null, null, null)));
        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void blankCriterionLabelIsRejected() {
        var request = withSections(List.of(new SectionInput("Speaking", null, null,
                List.of(new CriterionInput(" ", null, null)))));
        assertFalse(validator.validate(request).isEmpty());
    }
}
