package com.moovpark.moovparkbackend.services.payment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Trong tam: extractRegistrationRequestId phai song sot noi dung CK bi ngan
 * hang/app chen them text — day la dieu kien thuc te, khong phai edge case
 * hiem. Xem TuitionReferenceCode javadoc.
 */
class TuitionReferenceCodeTest {

    @Test
    void generatesPrefixedCode() {
        assertThat(TuitionReferenceCode.forRegistrationRequest(123)).isEqualTo("HP123");
    }

    @Test
    void throws_whenIdNull() {
        assertThatThrownBy(() -> TuitionReferenceCode.forRegistrationRequest(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void extractsId_fromExactCode() {
        assertThat(TuitionReferenceCode.extractRegistrationRequestId("HP123")).isEqualTo(123);
    }

    @Test
    void extractsId_fromNoisyBankContent() {
        assertThat(TuitionReferenceCode.extractRegistrationRequestId("NGUYEN VAN A CT HP4567 hoc phi thang 8"))
                .isEqualTo(4567);
    }

    @Test
    void isCaseInsensitive() {
        assertThat(TuitionReferenceCode.extractRegistrationRequestId("chuyen khoan hp789 xin cam on"))
                .isEqualTo(789);
    }

    @Test
    void returnsNull_whenNoCodePresent() {
        assertThat(TuitionReferenceCode.extractRegistrationRequestId("chuyen tien hoc phi cho con")).isNull();
    }

    @Test
    void returnsNull_whenContentNull() {
        assertThat(TuitionReferenceCode.extractRegistrationRequestId(null)).isNull();
    }

    @Test
    void roundTrips_generateThenExtract() {
        String code = TuitionReferenceCode.forRegistrationRequest(999888);
        assertThat(TuitionReferenceCode.extractRegistrationRequestId(code)).isEqualTo(999888);
    }
}
