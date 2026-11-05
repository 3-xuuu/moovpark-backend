package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.crm.CrmBrandKitService.Input;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Brand kit: ghép mặc định + ghi đè theo nước, kiểm giá trị, xem trước. */
@SpringBootTest
@ActiveProfiles("test")
class CrmBrandKitIT {

    @Autowired CrmBrandKitService service;
    @Autowired CrmBrandPreviewService previewService;
    @Autowired CrmEmailLayout layout;

    /** Chỉ điền các trường cần thiết; còn lại null (kế thừa). */
    private static Input input(String name, String logo, String primary, String accent, String legal, Map<String, String> social) {
        return new Input(name, logo, null, null, primary, null, accent, null, null, null, null, null, null, legal, null, null,
                social, null, null);
    }

    private static final Input EMPTY = new Input(null, null, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, null);

    /** Bảng dùng chung với các test khác: trả về trạng thái "không ghi đè gì" và xoá bộ nhớ đệm. */
    @AfterEach
    void cleanUp() {
        service.deleteOverride("VN", 1);
        service.deleteOverride("SG", 1);
        service.save("default", EMPTY, 1);
    }

    @Test
    @DisplayName("Chưa nhập gì: dùng đúng cấu hình yml")
    void defaultsToYml() {
        CrmBrand b = service.resolve("VN");
        assertEquals(layout.defaultBrand(), b);
        assertNull(b.legalAddress());
    }

    @Test
    @DisplayName("Nước ghi đè từng trường, phần còn lại theo bộ mặc định rồi yml")
    void marketOverridesFieldByField() {
        service.save("default", input("Acme", "https://cdn.example/global.png", "#112233", null, "Global HQ", Map.of("facebook", "https://fb.example/acme")), 1);
        service.save("sg", input(null, "https://cdn.example/sg.png", null, "#ff0000", "Singapore Pte", Map.of("linkedin", "https://in.example/acme")), 1);

        CrmBrand sg = service.resolve("SG");
        assertEquals("https://cdn.example/sg.png", sg.logoUrl(), "logo ghi đè");
        assertEquals("Singapore Pte", sg.legalAddress());
        assertEquals("#ff0000", sg.accent());
        assertEquals("Acme", sg.name(), "tên kế thừa bộ mặc định");
        assertEquals("#112233", sg.primary(), "màu chính kế thừa bộ mặc định");
        assertEquals("https://fb.example/acme", sg.social().get("facebook"), "mạng xã hội gộp hai tầng");
        assertEquals("https://in.example/acme", sg.social().get("linkedin"));

        CrmBrand vn = service.resolve("VN");
        assertEquals("https://cdn.example/global.png", vn.logoUrl(), "nước không ghi đè theo mặc định");
        assertEquals("Global HQ", vn.legalAddress());
        assertEquals(vn, service.resolve(null), "mã trống và mã lạ rơi về mặc định");
        assertEquals(vn, service.resolve("ZZZZ"));
    }

    @Test
    @DisplayName("view(): có giá trị riêng, giá trị dùng thật và giá trị kế thừa")
    void viewShowsOwnEffectiveAndInherited() {
        service.save("default", input("Acme", null, "#112233", null, null, null), 1);
        service.save("VN", input("Acme VN", null, null, null, null, null), 1);

        var view = service.view("vn");
        assertTrue(view.exists());
        assertEquals("Acme VN", view.values().brandName());
        assertNull(view.values().primaryColor(), "không ghi đè màu chính");
        assertEquals("Acme VN", view.effective().name());
        assertEquals("Acme", view.inherited().name(), "bỏ ghi đè thì quay về tên mặc định");
        assertEquals(1, view.revision());
        assertEquals(java.util.List.of("VN"), service.overriddenMarkets());
    }

    @Test
    @DisplayName("Giá trị sai bị từ chối: màu, font, URL http, mạng xã hội lạ, độ rộng logo, mã nước")
    void invalidValuesRejected() {
        assertThrows(BusinessException.class, () -> service.save("default", input(null, null, "red", null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("default", input(null, null, "#12345", null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("default", input(null, "http://insecure.example/l.png", null, null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("default", input(null, "javascript:alert(1)", null, null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("default", input(null, "https://x.example/a b.png", null, null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("default", input(null, null, null, null, null, Map.of("myspace", "https://x.example")), 1));
        assertThrows(BusinessException.class, () -> service.save("default",
                new Input(null, null, null, 5, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("default",
                new Input(null, null, null, null, null, null, null, null, null, null, "COMIC_SANS", null, null, null, null, null, null, null, null), 1));
        assertThrows(BusinessException.class, () -> service.save("VNM", EMPTY, 1));
        assertThrows(BusinessException.class, () -> service.deleteOverride("default", 1), "bộ mặc định không xoá được");
    }

    @Test
    @DisplayName("Lưu rồi xoá ghi đè: thư của nước đó quay về bộ mặc định ngay (bộ nhớ đệm bị xoá)")
    void deleteOverrideFallsBack() {
        service.save("default", input("Acme", null, null, null, null, null), 1);
        service.save("SG", input("Acme SG", null, null, null, null, null), 1);
        assertEquals("Acme SG", service.resolve("SG").name());

        service.deleteOverride("SG", 1);

        assertEquals("Acme", service.resolve("SG").name());
        assertFalse(service.view("SG").exists());
    }

    @Test
    @DisplayName("Lưu với revision cũ bị từ chối (409), đúng revision thì lưu được")
    void staleRevisionIsRejected() {
        service.save("default", input("Acme", null, null, null, null, null), 1);
        int rev = service.view("default").revision();

        service.save("default", input("Acme 2", null, null, null, null, null), 1, rev);
        assertThrows(com.moovpark.moovparkbackend.exceptions.ConflictException.class,
                () -> service.save("default", input("Acme 3", null, null, null, null, null), 1, rev));
        assertEquals("Acme 2", service.resolve(null).name(), "bản lưu cũ không ghi đè");
    }

    @Test
    @DisplayName("Xem trước dùng giá trị chưa lưu và không ghi gì")
    void previewUsesUnsavedValues() {
        var preview = previewService.preview("VN", input("Chưa Lưu", "https://cdn.example/draft.png", "#abcdef", "#ff0000", "Địa chỉ nháp", null));

        assertTrue(preview.newsletterHtml().contains("https://cdn.example/draft.png"));
        assertTrue(preview.newsletterHtml().contains("#ff0000"));
        assertTrue(preview.newsletterHtml().contains("Địa chỉ nháp"));
        assertTrue(preview.letterHtml().contains("Chưa Lưu"), "chữ ký thư 1-1 dùng tên thương hiệu");
        assertFalse(service.view("VN").exists(), "xem trước không tạo dòng nào");
        assertEquals(layout.defaultBrand(), service.resolve("VN"));
    }
}
