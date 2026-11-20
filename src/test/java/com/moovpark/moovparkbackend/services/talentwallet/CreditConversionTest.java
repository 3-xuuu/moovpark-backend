package com.moovpark.moovparkbackend.services.talentwallet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Quy đổi Moov Credits ⇄ tiền thật: VND 1 Credit = 1.000đ, USD 1 Credit = 5 cent. */
class CreditConversionTest {

    @Test
    @DisplayName("Credits → tiền thật theo từng loại tiền")
    void creditsToMinor() {
        assertThat(CreditConversion.toMinor("VND", 50)).isEqualTo(50_000);
        assertThat(CreditConversion.toMinor("VND", 200)).isEqualTo(200_000);
        assertThat(CreditConversion.toMinor("USD", 50)).isEqualTo(250);      // 2,5 USD
        assertThat(CreditConversion.toMinor("USD", 100)).isEqualTo(500);     // 5 USD
        assertThat(CreditConversion.toMinor("USD", 10_000)).isEqualTo(50_000); // 500 USD
    }

    @Test
    @DisplayName("Khoảng nạp 200–10.000 Credits khớp khoảng tiền cũ của ví (200.000–10.000.000đ, 10–500 USD)")
    void topUpRangeMatchesMoneyRange() {
        assertThat(CreditConversion.toMinor("VND", 200)).isEqualTo(200_000);
        assertThat(CreditConversion.toMinor("VND", 10_000)).isEqualTo(10_000_000);
        assertThat(CreditConversion.toMinor("USD", 200)).isEqualTo(1_000);
    }

    @Test
    @DisplayName("Tiền thật → Credits: chia hết thì số nguyên, không thì có phần lẻ")
    void minorToCredits() {
        assertThat(CreditConversion.toCredits("VND", 200_000)).isEqualTo(new BigDecimal("200"));
        assertThat(CreditConversion.toCredits("VND", 200_000).toString()).isEqualTo("200");
        assertThat(CreditConversion.toCredits("VND", 0).toString()).isEqualTo("0");
        assertThat(CreditConversion.toCredits("VND", -10_000).toString()).isEqualTo("-10");
        assertThat(CreditConversion.toCredits("VND", 1_500).toString()).isEqualTo("1.5");
        assertThat(CreditConversion.toCredits("USD", 250).toString()).isEqualTo("50");
        assertThat(CreditConversion.toCredits("USD", 7).toString()).isEqualTo("1.4");
    }

    @Test
    @DisplayName("Số đơn vị nhỏ nhất cho 1 Credit")
    void minorPerCredit() {
        assertThat(CreditConversion.minorPerCredit("VND")).isEqualTo(1_000);
        assertThat(CreditConversion.minorPerCredit("USD")).isEqualTo(5);
    }
}
