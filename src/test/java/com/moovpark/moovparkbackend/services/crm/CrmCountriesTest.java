package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CrmCountriesTest {

    @Test
    @DisplayName("Tên nước và cách viết hay gặp → ISO-2")
    void normalizesNamesAndCodes() {
        for (String vn : new String[]{"VN", "vn", " Vn ", "Vietnam", "Viet Nam", "Việt Nam", "VIỆT NAM"}) {
            assertEquals("VN", CrmCountries.normalize(vn), vn);
        }
        assertEquals("GB", CrmCountries.normalize("UK"));
        assertEquals("GB", CrmCountries.normalize("United Kingdom"));
        assertEquals("DE", CrmCountries.normalize("Germany"));
        assertEquals("DE", CrmCountries.normalize("Đức"));
        assertEquals("US", CrmCountries.normalize("USA"));
        assertEquals("SG", CrmCountries.normalize("Singapore"));
    }

    @Test
    @DisplayName("Chữ không phải nước → null; normalizeOrDefault thành nước mặc định")
    void unknownBecomesNullOrDefault() {
        assertNull(CrmCountries.normalize("Atlantis"));
        assertNull(CrmCountries.normalize("XX"));
        assertNull(CrmCountries.normalize(" "));
        assertNull(CrmCountries.normalize(null));
        assertEquals("VN", CrmCountries.normalizeOrDefault("Atlantis", "VN"));
        assertEquals("VN", CrmCountries.normalizeOrDefault(null, "VN"));
        assertEquals("SG", CrmCountries.normalizeOrDefault("sg", "VN"));
    }

    @Test
    @DisplayName("fold: bỏ dấu, đ→d, gộp dấu câu và khoảng trắng")
    void foldRemovesDiacritics() {
        assertEquals("da nang", CrmText.fold("  Đà Nẵng "));
        assertEquals("thua thien hue", CrmText.fold("Thừa Thiên-Huế"));
        assertEquals("tp hcm", CrmText.fold("TP.HCM"));
        assertEquals("", CrmText.fold(null));
    }
}
