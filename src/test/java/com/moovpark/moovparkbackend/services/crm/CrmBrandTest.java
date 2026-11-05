package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Màu dẫn xuất của brand: nền nhạt và màu chữ trên nút. */
class CrmBrandTest {

    private static CrmBrand brand(String accent, String footerBg) {
        return new CrmBrand("X", null, null, 160, "#074694", "#50cddf", accent, "#3c4b5c", "#eef9fb", footerBg, "SYSTEM",
                "X", null, null, "https://x.example", null, java.util.Map.of(), null, "PLAIN");
    }

    @Test
    @DisplayName("Pha trắng: 0% giữ nguyên, 100% ra trắng, 90% ra màu rất nhạt")
    void mixWithWhite() {
        assertEquals("#000000", CrmBrand.mixWithWhite("#000000", 0));
        assertEquals("#ffffff", CrmBrand.mixWithWhite("#123456", 1));
        assertEquals("#e6e6e6", CrmBrand.mixWithWhite("#000000", 0.9));
    }

    @Test
    @DisplayName("Chữ trên nút: nền nhấn sáng thì chữ tối, nền nhấn tối thì chữ trắng")
    void onAccentPicksReadableInk() {
        assertEquals("#0b1f3a", brand("#ff924e", "#0b1f3a").onAccent(), "cam sáng + xanh đậm: chữ xanh đậm");
        assertEquals("#ffffff", brand("#074694", "#0b1f3a").onAccent(), "xanh đậm: chữ trắng");
        assertEquals("#ffffff", brand("#7c1d1d", "#0b1f3a").onAccent(), "đỏ sẫm: chữ trắng");
    }

    @Test
    @DisplayName("Font lạ rơi về font hệ thống, không bao giờ trả chuỗi người dùng nhập")
    void unknownFontFallsBack() {
        CrmBrand b = new CrmBrand("X", null, null, 160, "#074694", "#50cddf", "#ff924e", "#3c4b5c", "#eef9fb", "#0b1f3a",
                "'; evil", "X", null, null, "https://x.example", null, java.util.Map.of(), null, "PLAIN");
        assertEquals(CrmBrand.FONTS.get("SYSTEM"), b.fontStack());
        assertTrue(CrmBrand.FONTS.containsKey("GEORGIA"));
    }
}
