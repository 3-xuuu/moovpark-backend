package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneCanonicalizerTest {

    @ParameterizedTest(name = "{0} + {1} → {2}")
    @CsvSource({
            // VN: trunk 0, +84, 84, khoảng trắng/chấm, mất số 0 đầu (Excel ép số)
            "0901234567,   VN, 84901234567",
            "+84 901 234 567, VN, 84901234567",
            "84901234567,  VN, 84901234567",
            "0901.234.567, VN, 84901234567",
            "901234567,    VN, 84901234567",
            "0084901234567, VN, 84901234567",
            // SG: không trunk 0
            "91234567,     SG, 6591234567",
            "+65 9123 4567, SG, 6591234567",
            // TH / ID / MY
            "0812345678,   TH, 66812345678",
            "081234567890, ID, 6281234567890",
            "012-3456789,  MY, 60123456789",
            // country lạ/null → mặc định VN
            "0901234567,   XX, 84901234567",
            "0901234567,   ,   84901234567",
    })
    void toE164(String raw, String country, String expected) {
        assertThat(PhoneCanonicalizer.toE164(raw, country)).contains(expected);
    }

    @Test
    void rejectsGarbage() {
        assertThat(PhoneCanonicalizer.toE164("", "VN")).isEmpty();
        assertThat(PhoneCanonicalizer.toE164("abc", "VN")).isEmpty();
        assertThat(PhoneCanonicalizer.toE164("123", "VN")).isEmpty();          // quá ngắn
        assertThat(PhoneCanonicalizer.toE164("12345678901234567", "VN")).isEmpty(); // quá dài
        assertThat(PhoneCanonicalizer.toE164(null, "VN")).isEmpty();
    }

    @Test
    void sameParentDifferentSpellings_collapseToOneKey() {
        String a = PhoneCanonicalizer.toE164("0901234567", "VN").orElseThrow();
        String b = PhoneCanonicalizer.toE164("+84901234567", "VN").orElseThrow();
        String c = PhoneCanonicalizer.toE164("84 90 123 4567", "VN").orElseThrow();
        assertThat(a).isEqualTo(b).isEqualTo(c);
    }

    @Test
    void toLocalDisplay_restoresTrunkZeroOnlyWhereCountryUsesIt() {
        assertThat(PhoneCanonicalizer.toLocalDisplay("84901234567", "VN")).isEqualTo("0901234567");
        assertThat(PhoneCanonicalizer.toLocalDisplay("6591234567", "SG")).isEqualTo("91234567");
        assertThat(PhoneCanonicalizer.toLocalDisplay("84901234567", "SG")).isEqualTo("84901234567"); // không khớp mã nước → giữ nguyên
    }

    @Test
    void looksLikePhone_distinguishesFromEmailAndNames() {
        assertThat(PhoneCanonicalizer.looksLikePhone("0901234567")).isTrue();
        assertThat(PhoneCanonicalizer.looksLikePhone("+84 (90) 123-4567")).isTrue();
        assertThat(PhoneCanonicalizer.looksLikePhone("parent@email.com")).isFalse();
        assertThat(PhoneCanonicalizer.looksLikePhone("Nguyen Van A")).isFalse();
        assertThat(PhoneCanonicalizer.looksLikePhone("123")).isFalse();
    }

    @Test
    void loginCandidates_triesVietnamFirstThenOtherCountries() {
        var candidates = PhoneCanonicalizer.loginCandidates("0901234567");
        assertThat(candidates).isNotEmpty();
        assertThat(candidates.get(0)).isEqualTo("84901234567");
        assertThat(candidates).contains("66901234567", "62901234567");
        // Quốc tế tường minh → đúng 1 ứng viên.
        assertThat(PhoneCanonicalizer.loginCandidates("+6591234567")).containsExactly("6591234567");
        // Không phải SĐT → rỗng.
        assertThat(PhoneCanonicalizer.loginCandidates("parent@email.com")).isEmpty();
    }
}
