package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Chặn lỗi "thêm nước vào một map mà quên map kia".
 *
 * <p><b>Vì sao cần test này thay vì chỉ cẩn thận khi sửa?</b> Đây đúng là lỗi đã
 * xảy ra: Croatia gia nhập Eurozone 01/01/2023 nhưng thiếu ở CẢ HAI map, còn nhóm
 * Đông Âu thì có nước nằm trong map này mà không nằm trong map kia. Hậu quả im
 * lặng: partner rơi về fallback {@code Asia/Singapore} (UTC+8) → "hôm nay" của
 * business day lệch 5–7 giờ so với giờ địa phương châu Âu → đếm điểm danh/scan sai
 * ngày. Không có exception nào được ném, không ai biết cho tới khi đối chiếu số.</p>
 *
 * <p>Quét toàn bộ ~250 mã ISO thay vì so hai danh sách chép tay, vì danh sách chép
 * tay cũng là thứ có thể quên cập nhật.</p>
 */
class CountryMapParityTest {

    /**
     * Singapore là ngoại lệ hợp lệ DUY NHẤT: {@code TimeZoneResolver.DEFAULT_ZONE}
     * chính là {@code Asia/Singapore}, nên không phân biệt được "đã map" với "rơi
     * về mặc định" cho riêng nước này.
     */
    private static final String DEFAULT_ZONE_COUNTRY = "SG";

    @Test
    void everyCountryWithACurrencyAlsoHasATimezone() {
        List<String> missing = new ArrayList<>();
        for (String country : Locale.getISOCountries()) {
            if (!CurrencyResolver.isSupportedCountry(country)) continue;
            if (DEFAULT_ZONE_COUNTRY.equals(country)) continue;
            if (TimeZoneResolver.fromCountry(country).equals(TimeZoneResolver.DEFAULT_ZONE)) {
                missing.add(country);
            }
        }
        assertTrue(missing.isEmpty(),
                "Các nước có currency nhưng THIẾU timezone (sẽ rơi về UTC+8, sai business day): " + missing);
    }

    @Test
    void everyCountryWithATimezoneAlsoHasACurrency() {
        List<String> missing = new ArrayList<>();
        for (String country : Locale.getISOCountries()) {
            if (DEFAULT_ZONE_COUNTRY.equals(country)) continue;
            boolean hasZone = !TimeZoneResolver.fromCountry(country).equals(TimeZoneResolver.DEFAULT_ZONE);
            if (hasZone && !CurrencyResolver.isSupportedCountry(country)) {
                missing.add(country);
            }
        }
        assertTrue(missing.isEmpty(),
                "Các nước có timezone nhưng THIẾU currency (sẽ rơi về SGD): " + missing);
    }

    /**
     * Croatia dùng EUR từ 01/01/2023. Giữ riêng một test đặt tên rõ ràng vì đây là
     * lỗi thật đã lọt, và tên test là thứ người sau đọc được khi nó đỏ.
     */
    @Test
    void croatiaIsInTheEurozone() {
        assertEquals("EUR", CurrencyResolver.fromCountry("HR"));
        assertEquals("Europe/Zagreb", TimeZoneResolver.fromCountry("HR").getId());
    }

    @Test
    void subscriptionPricingUsesVndForVietnamAndUsdEverywhereElse() {
        assertEquals("VND", CurrencyResolver.resolveSubscriptionCurrency("VN"));
        assertEquals("USD", CurrencyResolver.resolveSubscriptionCurrency("FR"));
        assertEquals("USD", CurrencyResolver.resolveSubscriptionCurrency("US"));
        assertEquals("USD", CurrencyResolver.resolveSubscriptionCurrency(null));
    }

    /**
     * Currency 0 chữ số thập phân phải được khai trong {@code minorUnitsPerMajor},
     * nếu không số tiền sai đúng 100 lần. ISK là nước mới nhất rơi vào nhóm này.
     */
    @Test
    void zeroDecimalCurrenciesUseAFactorOfOne() {
        for (String code : List.of("VND", "IDR", "JPY", "KRW", "ISK")) {
            assertEquals(1, CurrencyResolver.minorUnitsPerMajor(code), code + " phải là currency 0 chữ số thập phân");
        }
    }

    @Test
    void twoDecimalCurrenciesUseAFactorOfOneHundred() {
        for (String code : List.of("USD", "SGD", "EUR", "GBP", "PLN", "CZK", "HUF", "RON", "BGN", "TRY", "ILS", "UAH")) {
            assertEquals(100, CurrencyResolver.minorUnitsPerMajor(code), code + " phải là currency 2 chữ số thập phân");
        }
    }
}
