package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.services.PlatformSettingsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cờ của Phase F. {@code APP_CRM_FORMS_ENABLED} mặc định tắt: deploy code mới không tự mở form công khai. Admin còn bật/tắt
 * được bằng cờ trong DB (khoá {@code forms}, cùng cơ chế các cờ CRM khác), nên mọi chỗ dùng phải hỏi {@link #enabled()}.
 */
@Component
public class CrmFormConfig {

    static final String FLAG = "forms";
    static final String EVENTS_FLAG = "formEvents";

    private final boolean enabled;
    private final boolean eventsEnabled;
    private final String webBaseUrl;
    private final PlatformSettingsService platformSettings;

    public CrmFormConfig(@Value("${app.crm.forms.enabled:false}") boolean enabled,
                         @Value("${app.crm.forms.events-enabled:false}") boolean eventsEnabled,
                         @Value("${app.crm.forms.web-base-url:https://moovpark.com}") String webBaseUrl,
                         PlatformSettingsService platformSettings) {
        this.enabled = enabled;
        this.eventsEnabled = eventsEnabled;
        this.webBaseUrl = webBaseUrl.endsWith("/") ? webBaseUrl.substring(0, webBaseUrl.length() - 1) : webBaseUrl;
        this.platformSettings = platformSettings;
    }

    /** Giá trị theo cấu hình môi trường (chưa tính cờ DB). */
    public boolean enabledByConfig() {
        return enabled;
    }

    /** Cờ cuối cùng: cờ DB (nếu admin đã đặt) thắng cấu hình môi trường. */
    public boolean enabled() {
        Boolean override = platformSettings.overrides().get(FLAG);
        return override != null ? override : enabled;
    }

    public boolean eventsEnabledByConfig() {
        return eventsEnabled;
    }

    /**
     * Chế độ sự kiện (số chỗ, vé, thư .ics, nhắc, check-in). Cần cả cờ form lẫn cờ riêng của sự kiện, để bật form thường
     * trước rồi bật sự kiện sau khi đã thử thư thật.
     */
    public boolean eventsEnabled() {
        if (!enabled()) return false;
        Boolean override = platformSettings.overrides().get(EVENTS_FLAG);
        return override != null ? override : eventsEnabled;
    }

    /** Link công khai của một form, dùng cho nút copy và mã QR. */
    public String publicUrl(String slug) {
        return webBaseUrl + "/f/" + slug;
    }
}
