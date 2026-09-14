package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Trọng tâm: extract phải sống sót nội dung CK bị ngân hàng/app chèn thêm text —
 * điều kiện thực tế, không phải edge case. Đợt D: mã theo KHOẢN (HP/NB/DK), không theo
 * registration.
 */
class TuitionReferenceCodeTest {

    @Test
    void generatesPrefixBySourceType() {
        assertThat(TuitionReferenceCode.forSource(TuitionPaymentSourceType.TUITION_CHARGE, 123)).isEqualTo("HP123");
        assertThat(TuitionReferenceCode.forSource(TuitionPaymentSourceType.MOOVPASS_TOPUP, 77)).isEqualTo("NB77");
        assertThat(TuitionReferenceCode.forSource(TuitionPaymentSourceType.REGISTRATION, 9)).isEqualTo("DK9");
    }

    @Test
    void guestOrder_notSupported_usesOwnOrderCode() {
        assertThat(TuitionReferenceCode.supports(TuitionPaymentSourceType.GUEST_ORDER)).isFalse();
        assertThatThrownBy(() -> TuitionReferenceCode.forSource(TuitionPaymentSourceType.GUEST_ORDER, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TuitionReferenceCode.forSource(TuitionPaymentSourceType.TUITION_CHARGE, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void extractsFromExactAndNoisyContent_caseInsensitive() {
        assertThat(TuitionReferenceCode.extract("HP123"))
                .isEqualTo(new TuitionReferenceCode.Ref(TuitionPaymentSourceType.TUITION_CHARGE, 123));
        assertThat(TuitionReferenceCode.extract("NGUYEN VAN A CT hp4567 hoc phi thang 8"))
                .isEqualTo(new TuitionReferenceCode.Ref(TuitionPaymentSourceType.TUITION_CHARGE, 4567));
        assertThat(TuitionReferenceCode.extract("chuyen khoan nb789 xin cam on"))
                .isEqualTo(new TuitionReferenceCode.Ref(TuitionPaymentSourceType.MOOVPASS_TOPUP, 789));
        assertThat(TuitionReferenceCode.extract("DK12 tien hoc"))
                .isEqualTo(new TuitionReferenceCode.Ref(TuitionPaymentSourceType.REGISTRATION, 12));
    }

    @Test
    void ignoresPrefixGluedIntoOtherWords() {
        // "SHP123" hay "HPX" không phải mã — cần ranh giới từ để không khớp nhầm tên viết tắt.
        assertThat(TuitionReferenceCode.extract("SHP123 chuyen tien")).isNull();
        assertThat(TuitionReferenceCode.extract("chuyen tien hoc phi cho con")).isNull();
        assertThat(TuitionReferenceCode.extract(null)).isNull();
    }

    @Test
    void roundTrips() {
        String code = TuitionReferenceCode.forSource(TuitionPaymentSourceType.TUITION_CHARGE, 999888);
        assertThat(TuitionReferenceCode.extract(code).sourceRefId()).isEqualTo(999888);
    }
}
