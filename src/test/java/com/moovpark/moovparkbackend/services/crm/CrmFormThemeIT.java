package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmFormKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.FormView;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.SaveRequest;
import com.moovpark.moovparkbackend.services.crm.CrmFormThemeService.ImageKind;
import com.moovpark.moovparkbackend.services.crm.CrmFormThemeService.ThemeInput;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

/** Giao diện riêng của form (Phase F, lát 1 và 2): lưu có kiểm tra, hiện ở trang công khai, trang vé, thư vé; nhân bản mang theo. */
@SpringBootTest(properties = {"app.crm.forms.enabled=true", "app.crm.forms.events-enabled=true"})
@ActiveProfiles("test")
class CrmFormThemeIT {

    private static final String CDN = "https://cdn.example.test";
    private static final String LOGO_FILE = "0b1f3a5c-1d4e-4b7a-9c2d-5e6f7a8b9c0d.png";
    private static final String COVER_FILE = "7c2d1e3f-4a5b-4c6d-8e9f-0a1b2c3d4e5f.jpg";

    @Autowired CrmFormService formService;
    @Autowired CrmFormThemeService themeService;
    @Autowired CrmFormEventService eventService;
    @Autowired CrmFormSubmissionService submitService;
    @Autowired UserRepository userRepository;
    @MockBean EmailService emailService;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Integer actor() {
        String email = "theme-admin-" + uid() + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName("Theme admin")
                .isActive(true).roles(Set.of(UserRole.SYSTEM_ADMIN)).build()).getId();
    }

    private FormView eventForm(Integer actor) {
        FormView created = formService.create(new SaveRequest(null, CrmFormKind.EVENT, "en", "Gala " + uid(), null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null), actor);
        OffsetDateTime start = OffsetDateTime.now().plusDays(3);
        eventService.saveSettings(created.id(), new CrmFormEventService.EventSettings(start, start.plusHours(2), "Asia/Ho_Chi_Minh",
                "Hà Nội", null, 10, true, List.of(), null), actor);
        return formService.publish(created.id(), actor);
    }

    @Test
    @DisplayName("Lưu giao diện hợp lệ: màu chuẩn hoá chữ thường, hiện ở form công khai và trang vé; chuỗi rỗng gỡ từng trường")
    void saveAndExpose() {
        Integer actor = actor();
        FormView form = eventForm(actor);
        assertTrue(form.theme().isEmpty(), "form mới chưa có giao diện riêng");

        var saved = themeService.save(form.id(), new ThemeInput(CDN + "/crm-forms/"+LOGO_FILE+"", CDN + "/crm-forms/"+COVER_FILE+"",
                "#E11D48", "#FDE047", "  Liên hệ: hello@sukien.vn  "), actor);
        assertEquals("#e11d48", saved.accentColor());
        assertEquals("#fde047", saved.backgroundColor());
        assertEquals("Liên hệ: hello@sukien.vn", saved.footerText());

        var publicForm = submitService.publicForm(form.slug());
        assertEquals(CDN + "/crm-forms/"+LOGO_FILE+"", publicForm.theme().logoUrl());
        assertEquals("#e11d48", publicForm.theme().accentColor());

        var reg = submitService.submit(form.slug(), new CrmFormSubmissionService.Submit(
                new java.util.HashMap<>(java.util.Map.of("name", "Khách", "email", "th-" + uid() + "@example.com")), "idem-" + uid() + uid(), null, null));
        assertEquals(CDN + "/crm-forms/"+COVER_FILE+"", eventService.ticket(reg.ticketToken()).theme().coverUrl());

        // Chuỗi rỗng gỡ đúng trường được nêu, giữ nguyên phần còn lại; null giữ nguyên.
        var cleared = themeService.save(form.id(), new ThemeInput("", null, "", null, null), actor);
        assertNull(cleared.logoUrl());
        assertNull(cleared.accentColor());
        assertEquals(CDN + "/crm-forms/"+COVER_FILE+"", cleared.coverUrl());
        assertEquals("#fde047", cleared.backgroundColor());
    }

    @Test
    @DisplayName("Từ chối: ảnh ngoài hệ thống, http, ký tự nguy hiểm; màu sai; chân trang quá dài")
    void rejectsBadInput() {
        Integer actor = actor();
        FormView form = eventForm(actor);
        for (String bad : new String[]{"https://evil.example/pixel.png", "http://cdn.example.test/a.png", CDN + "evil/a.png",
                CDN + "/a b.png", CDN + "/a\".png", CDN + "/<x>.png", CDN + "/" + "a".repeat(600),
                // Tiền tố đúng nhưng không phải tệp do upload() sinh ra: đi ngược thư mục, query, thư mục khác, không phải UUID, đuôi SVG.
                CDN + "/../other-bucket/" + LOGO_FILE, CDN + "/crm-forms/../x/" + LOGO_FILE, CDN + "/crm-forms/" + LOGO_FILE + "?x=1",
                CDN + "/crm-forms/" + LOGO_FILE + "#f", CDN + "/crm-forms/%2e%2e/" + LOGO_FILE, CDN + "/talent-cv/" + LOGO_FILE,
                CDN + "/crm-forms/logo.png", CDN + "/crm-forms/0b1f3a5c-1d4e-4b7a-9c2d-5e6f7a8b9c0d.svg",
                CDN + "/crm-forms/sub/" + LOGO_FILE}) {
            BusinessException e = assertThrows(BusinessException.class,
                    () -> themeService.save(form.id(), new ThemeInput(bad, null, null, null, null), actor), bad);
            assertEquals("CRM_FORM_THEME_IMAGE_INVALID", e.getErrorCode());
        }
        for (String bad : new String[]{"red", "#fff", "#12345g", "#123456;background:url(x)", "rgb(0,0,0)"}) {
            BusinessException e = assertThrows(BusinessException.class,
                    () -> themeService.save(form.id(), new ThemeInput(null, null, bad, null, null), actor), bad);
            assertEquals("CRM_FORM_THEME_COLOR_INVALID", e.getErrorCode());
        }
        // Màu nhấn quá nhạt so với nền trắng thì nút biến mất: bị từ chối; màu nền đầu trang thì nhạt cũng được vì chữ tự đổi.
        for (String light : new String[]{"#ffffff", "#f5f5f5", "#facc15"}) {
            assertEquals("CRM_FORM_THEME_ACCENT_TOO_LIGHT", assertThrows(BusinessException.class,
                    () -> themeService.save(form.id(), new ThemeInput(null, null, light, null, null), actor), light).getErrorCode());
        }
        themeService.save(form.id(), new ThemeInput(null, null, null, "#ffffff", null), actor);
        assertEquals("CRM_FORM_THEME_FOOTER_TOO_LONG", assertThrows(BusinessException.class,
                () -> themeService.save(form.id(), new ThemeInput(null, null, null, null, "x".repeat(1001)), actor)).getErrorCode());
        themeService.save(form.id(), new ThemeInput(null, null, null, "", null), actor);
        assertTrue(formService.get(form.id()).theme().isEmpty(), "lỗi thì không lưu gì");
    }

    @Test
    @DisplayName("Tải ảnh: chỉ JPG/PNG/WebP/GIF, quá dung lượng bị từ chối, tệp rỗng bị từ chối")
    void uploadValidation() {
        Integer actor = actor();
        FormView form = eventForm(actor);
        var svg = new MockMultipartFile("file", "a.svg", "image/svg+xml", "<svg onload=alert(1)/>".getBytes());
        assertEquals("CRM_FORM_THEME_IMAGE_INVALID", assertThrows(BusinessException.class,
                () -> themeService.upload(form.id(), ImageKind.LOGO, svg)).getErrorCode());
        var pdf = new MockMultipartFile("file", "a.png", "application/pdf", new byte[]{1, 2, 3});
        assertEquals("CRM_FORM_THEME_IMAGE_INVALID", assertThrows(BusinessException.class,
                () -> themeService.upload(form.id(), ImageKind.COVER, pdf)).getErrorCode());
        var empty = new MockMultipartFile("file", "a.png", "image/png", new byte[0]);
        assertEquals("CRM_FORM_THEME_IMAGE_INVALID", assertThrows(BusinessException.class,
                () -> themeService.upload(form.id(), ImageKind.LOGO, empty)).getErrorCode());
        var big = new MockMultipartFile("file", "a.png", "image/png", new byte[(int) CrmFormThemeService.MAX_LOGO_BYTES + 1]);
        assertEquals("CRM_FORM_THEME_IMAGE_TOO_LARGE", assertThrows(BusinessException.class,
                () -> themeService.upload(form.id(), ImageKind.LOGO, big)).getErrorCode());
    }

    @Test
    @DisplayName("Nhân bản form mang theo giao diện; thư vé mang logo, màu nút và chân trang của sự kiện")
    void duplicateAndMail() {
        Integer actor = actor();
        FormView form = eventForm(actor);
        themeService.save(form.id(), new ThemeInput(CDN + "/crm-forms/"+LOGO_FILE+"", null, "#e11d48", "#fde047", "Hẹn gặp bạn!"), actor);

        FormView copy = formService.duplicate(form.id(), actor);
        assertEquals(CDN + "/crm-forms/"+LOGO_FILE+"", copy.theme().logoUrl());
        assertEquals("#e11d48", copy.theme().accentColor());
        assertEquals("Hẹn gặp bạn!", copy.theme().footerText());

        String email = "th-mail-" + uid() + "@example.com";
        submitService.submit(form.slug(), new CrmFormSubmissionService.Submit(
                new java.util.HashMap<>(java.util.Map.of("name", "Khách", "email", email)), "idem-" + uid() + uid(), null, null));
        org.mockito.ArgumentCaptor<String> html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailService, org.mockito.Mockito.timeout(5000).atLeastOnce()).sendEmailWithAttachment(eq(email), anyString(), html.capture(),
                eq("event.ics"), any(byte[].class), anyString());
        String body = html.getValue();
        assertTrue(body.contains(CDN + "/crm-forms/"+LOGO_FILE+""), "logo sự kiện trong thư");
        assertTrue(body.contains("background-color:#e11d48"), "nút theo màu nhấn");
        assertTrue(body.contains("Hẹn gặp bạn!"), "chân trang riêng");
        assertNotNull(copy.id());
    }
}
