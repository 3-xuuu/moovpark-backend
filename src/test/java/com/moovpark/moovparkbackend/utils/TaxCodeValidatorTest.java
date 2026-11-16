package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaxCodeValidatorTest {

    @Test
    void vietnamAcceptsTenAndThirteenDigits() {
        for (String ok : new String[]{"0312345678", "0312345678-001", "0312345678001", " 0312345678 "}) {
            assertThatCode(() -> TaxCodeValidator.assertValid(true, ok, "VN")).as(ok).doesNotThrowAnyException();
        }
    }

    @Test
    void vietnamRejectsAnythingElse() {
        for (String bad : new String[]{"INVALID-123", "031234567", "03123456789", "0312345678-01", "abc0312345", "03123 45678"}) {
            assertThatThrownBy(() -> TaxCodeValidator.assertValid(true, bad, "VN")).as(bad)
                    .isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void missingCountryIsTreatedAsVietnam() {
        assertThatThrownBy(() -> TaxCodeValidator.assertValid(true, "INVALID-123", null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> TaxCodeValidator.assertValid(true, "INVALID-123", " "))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void otherCountriesOnlyCheckLengthAndCharacters() {
        assertThatCode(() -> TaxCodeValidator.assertValid(true, "201912345K", "SG")).doesNotThrowAnyException();
        assertThatCode(() -> TaxCodeValidator.assertValid(true, "123-45-6789", "US")).doesNotThrowAnyException();
        assertThatThrownBy(() -> TaxCodeValidator.assertValid(true, "ab", "SG")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> TaxCodeValidator.assertValid(true, "<script>1</script>", "SG"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void notCheckedWithoutVatInvoiceOrWithoutCode() {
        assertThatCode(() -> TaxCodeValidator.assertValid(false, "INVALID-123", "VN")).doesNotThrowAnyException();
        assertThatCode(() -> TaxCodeValidator.assertValid(null, "INVALID-123", "VN")).doesNotThrowAnyException();
        assertThatCode(() -> TaxCodeValidator.assertValid(true, null, "VN")).doesNotThrowAnyException();
        assertThatCode(() -> TaxCodeValidator.assertValid(true, "  ", "VN")).doesNotThrowAnyException();
    }
}
