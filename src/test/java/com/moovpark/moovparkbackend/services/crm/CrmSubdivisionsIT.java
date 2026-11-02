package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Danh mục tỉnh/thành Việt Nam (34 tỉnh mới + bí danh 63 tỉnh cũ) và cách tra mã từ chữ người nhập. */
@SpringBootTest
@ActiveProfiles("test")
class CrmSubdivisionsIT {

    /** 63 tỉnh/thành trước 12/6/2025: mỗi cái phải tra ra một tỉnh mới. */
    private static final List<String> OLD_PROVINCES = List.of(
            "Hà Nội", "Hồ Chí Minh", "Hải Phòng", "Đà Nẵng", "Cần Thơ", "An Giang", "Bà Rịa - Vũng Tàu", "Bắc Giang", "Bắc Kạn",
            "Bạc Liêu", "Bắc Ninh", "Bến Tre", "Bình Định", "Bình Dương", "Bình Phước", "Bình Thuận", "Cà Mau", "Cao Bằng",
            "Đắk Lắk", "Đắk Nông", "Điện Biên", "Đồng Nai", "Đồng Tháp", "Gia Lai", "Hà Giang", "Hà Nam", "Hà Tĩnh", "Hải Dương",
            "Hậu Giang", "Hòa Bình", "Hưng Yên", "Khánh Hòa", "Kiên Giang", "Kon Tum", "Lai Châu", "Lâm Đồng", "Lạng Sơn", "Lào Cai",
            "Long An", "Nam Định", "Nghệ An", "Ninh Bình", "Ninh Thuận", "Phú Thọ", "Phú Yên", "Quảng Bình", "Quảng Nam", "Quảng Ngãi",
            "Quảng Ninh", "Quảng Trị", "Sóc Trăng", "Sơn La", "Tây Ninh", "Thái Bình", "Thái Nguyên", "Thanh Hóa", "Thừa Thiên Huế",
            "Tiền Giang", "Trà Vinh", "Tuyên Quang", "Vĩnh Long", "Vĩnh Phúc", "Yên Bái");

    @Autowired CrmSubdivisions subdivisions;

    @Test
    @DisplayName("Có đúng 34 tỉnh/thành Việt Nam, mã duy nhất")
    void catalogueHas34Provinces() {
        var list = subdivisions.list("VN");
        assertEquals(34, list.size());
        assertEquals(34, list.stream().map(Map.Entry::getKey).collect(Collectors.toSet()).size());
        assertTrue(subdivisions.exists("VN", "DA-NANG"));
        assertEquals("Đà Nẵng", subdivisions.nameOf("VN", "DA-NANG"));
    }

    @Test
    @DisplayName("Mỗi tên trong 63 tỉnh cũ tra ra một tỉnh mới; sau sáp nhập Quảng Nam thuộc Đà Nẵng")
    void everyOldProvinceResolves() {
        assertEquals(63, OLD_PROVINCES.size());
        Set<String> codes = subdivisions.list("VN").stream().map(Map.Entry::getKey).collect(Collectors.toSet());
        for (String old : OLD_PROVINCES) {
            String code = subdivisions.resolve("VN", old);
            assertNotNull(code, old + " không khớp tỉnh nào");
            assertTrue(codes.contains(code), old + " → " + code);
        }
        assertEquals("DA-NANG", subdivisions.resolve("VN", "Quảng Nam"));
        assertEquals("HO-CHI-MINH", subdivisions.resolve("VN", "Bình Dương"));
        assertEquals("HUE", subdivisions.resolve("VN", "Thừa Thiên Huế"));
    }

    @Test
    @DisplayName("Có dấu, không dấu, viết hoa, tiền tố hành chính, viết tắt và địa chỉ có dấu phẩy đều ra cùng mã")
    void resolvesCommonSpellings() {
        for (String s : new String[]{"Đà Nẵng", "da nang", "ĐÀ NẴNG", "Tỉnh Đà Nẵng", "TP. Đà Nẵng", "Thành phố Đà Nẵng", "Quận Hải Châu, Đà Nẵng"}) {
            assertEquals("DA-NANG", subdivisions.resolve("VN", s), s);
        }
        for (String s : new String[]{"TP.HCM", "TPHCM", "HCM", "Sài Gòn", "Saigon", "Ho Chi Minh City", "Quận 1, TP HCM", "Thành phố Hồ Chí Minh"}) {
            assertEquals("HO-CHI-MINH", subdivisions.resolve("VN", s), s);
        }
        assertEquals("NGHE-AN", subdivisions.resolve("VN", "Tỉnh Nghệ An"));
    }

    @Test
    @DisplayName("Không khớp hoặc nước chưa có danh mục (SG) → null để khách chia theo cả nước")
    void unknownResolvesToNull() {
        assertNull(subdivisions.resolve("VN", "Atlantis"));
        assertNull(subdivisions.resolve("VN", null));
        assertNull(subdivisions.resolve("VN", "  "));
        assertNull(subdivisions.resolve("SG", "Orchard"));
        assertFalse(subdivisions.exists("SG", "DA-NANG"));
        assertEquals(List.of(), subdivisions.list("SG"));
    }

    @Autowired CrmGeoBackfill geoBackfill;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    @DisplayName("Backfill: khách có sẵn tỉnh mà chưa có mã tỉnh được điền; chạy lại không làm gì")
    void backfillFillsExistingContacts() {
        jdbc.update("INSERT INTO crm_contacts (email, email_hash, source, province, country) VALUES ('x', ?, 'MANUAL', ?, 'VN')",
                "bf-" + java.util.UUID.randomUUID(), "Quảng Nam");
        Integer id = jdbc.queryForObject("SELECT max(id) FROM crm_contacts", Integer.class);
        assertNull(jdbc.queryForObject("SELECT subdivision_code FROM crm_contacts WHERE id = ?", String.class, id));

        int filled = geoBackfill.backfill();

        assertTrue(filled >= 1);
        assertEquals("DA-NANG", jdbc.queryForObject("SELECT subdivision_code FROM crm_contacts WHERE id = ?", String.class, id));
        assertEquals(0, geoBackfill.backfill(), "lần chạy kế tiếp không còn gì để điền");
    }
}
