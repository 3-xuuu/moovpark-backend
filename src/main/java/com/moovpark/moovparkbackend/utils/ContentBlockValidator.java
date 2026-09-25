package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ContentBlock;

import java.util.Map;
import java.util.Set;

/**
 * ContentBlockValidator — rào chắn server-side cho khối tự do (Pha C1). Mirror
 * NavConfigValidator: đây cũng là surface public (subdomain khách), không phải
 * admin-only. `body` (richtext) render qua MarkdownRenderer ở FE (sanitizer
 * allowlist đã có sẵn cho AboutBlock paragraph) — validator ở đây KHÔNG sanitize
 * HTML (đó là việc của FE renderer), chỉ chặn lạm dụng (số lượng, độ dài, type lạ).
 */
public final class ContentBlockValidator {

    private static final int MAX_BLOCKS = 20;
    private static final int MAX_BODY_LENGTH = 5000;
    private static final Set<String> VALID_TYPES = Set.of("richtext", "image", "spacer");

    private ContentBlockValidator() {}

    public static void validate(Map<String, ContentBlock> blocks) {
        if (blocks == null) return;
        if (blocks.size() > MAX_BLOCKS) {
            throw new BusinessException("Too many custom blocks (maximum " + MAX_BLOCKS + ")");
        }
        for (Map.Entry<String, ContentBlock> e : blocks.entrySet()) {
            ContentBlock b = e.getValue();
            if (b.getId() == null || b.getId().isBlank()) {
                throw new BusinessException("Custom block is missing an id");
            }
            if (!e.getKey().equals(b.getId())) {
                throw new BusinessException("Custom block id does not match the key in the map: " + e.getKey());
            }
            if (b.getType() == null || !VALID_TYPES.contains(b.getType())) {
                throw new BusinessException("Invalid custom block type: " + b.getType());
            }
            if (b.getBody() != null && b.getBody().length() > MAX_BODY_LENGTH) {
                throw new BusinessException("Content of block \"" + b.getId() + "\" is too long (maximum " + MAX_BODY_LENGTH + " characters)");
            }
        }
    }
}
