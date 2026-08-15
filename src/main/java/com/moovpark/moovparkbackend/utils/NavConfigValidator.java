package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.NavItem;

import java.util.List;
import java.util.regex.Pattern;

/**
 * NavConfigValidator — rao chan server-side cho menu header tuy bien (Pha D3).
 *
 * WHY validate o BE (khong chi FE form)? → tenant_settings.nav_config public ra
 * trang landing cua chinh subdomain khach (khong phai admin-only surface) — cung
 * muc rui ro voi customCss (page.tsx:96). Xem TENANT_TEMPLATE_BUILDER_PLAN §D.3.
 */
public final class NavConfigValidator {

    private static final int MAX_TOP_LEVEL = 20;
    private static final Pattern HTTPS_URL = Pattern.compile("^https?://.+", Pattern.CASE_INSENSITIVE);

    private NavConfigValidator() {}

    public static void validate(List<NavItem> items) {
        if (items == null) return;
        if (items.size() > MAX_TOP_LEVEL) {
            throw new BusinessException("Menu quá nhiều mục (tối đa " + MAX_TOP_LEVEL + ")");
        }
        for (NavItem item : items) {
            validateItem(item, true);
        }
    }

    private static void validateItem(NavItem item, boolean topLevel) {
        if (item.id() == null || item.id().isBlank()) {
            throw new BusinessException("Mục menu thiếu id");
        }
        if (item.type() == null) {
            throw new BusinessException("Mục menu \"" + item.label() + "\" thiếu type");
        }
        switch (item.type()) {
            case "url" -> {
                // Chặn javascript:/data: — XSS qua href. Bắt buộc http(s) tuyệt đối.
                if (item.target() == null || !HTTPS_URL.matcher(item.target()).matches()) {
                    throw new BusinessException(
                            "Link ngoài phải bắt đầu bằng http:// hoặc https://: \"" + item.label() + "\"");
                }
            }
            case "page", "section" -> {
                if (item.target() == null || item.target().isBlank()) {
                    throw new BusinessException("Mục menu \"" + item.label() + "\" thiếu đích");
                }
            }
            case "group" -> {
                if (!topLevel) {
                    throw new BusinessException("Menu chỉ hỗ trợ tối đa 2 cấp — không được lồng nhóm trong nhóm");
                }
            }
            default -> throw new BusinessException("Loại mục menu không hợp lệ: " + item.type());
        }
        if (item.children() != null) {
            if (!"group".equals(item.type())) {
                throw new BusinessException("Chỉ mục kiểu Nhóm mới có menu con: \"" + item.label() + "\"");
            }
            for (NavItem child : item.children()) {
                if (child.children() != null && !child.children().isEmpty()) {
                    throw new BusinessException("Menu chỉ hỗ trợ tối đa 2 cấp");
                }
                validateItem(child, false);
            }
        }
    }
}
