package com.moovpark.moovparkbackend.services.points;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.util.HashSet;
import java.util.Set;

/**
 * Giải lựa chọn size / topping của một dòng đơn (docs/WALLET_RECEIPTS_VAT_PLAN.md §6 Đợt D).
 *
 * <p><b>WHY máy chủ tự tính điểm cộng:</b> client chỉ gửi id của lựa chọn. Nếu client gửi cả số điểm, một
 * request giả có thể đặt {@code extraPoints = 0} để mua topping miễn phí. Bảng giá thật nằm ở
 * {@code option_groups} của món — nguồn duy nhất đáng tin.</p>
 *
 * <p><b>WHY chụp snapshot:</b> chủ quán sửa tên / giá topping sau đó không được đổi biên nhận đã in, nên
 * dòng đơn lưu nguyên tên và điểm cộng LÚC BÁN (giống {@code nameSnapshot}, {@code vatRateSnapshot}).</p>
 *
 * <p>Định dạng request ({@code ChargeLine.options}): object {@code groupId → [choiceId, ...]}, ví dụ
 * {@code {"size":["L"],"topping":["pearl","jelly"]}}. Nhóm {@code required} phải có ít nhất 1 lựa chọn,
 * mọi nhóm không vượt {@code maxSelect}. Không lặp lựa chọn trong một nhóm.</p>
 *
 * <p>Topping / size chỉ cộng điểm, KHÔNG trừ kho riêng (chốt 4.5): kho chỉ tính món chính.</p>
 */
final class PointOptionResolver {

    /** Kết quả: điểm cộng thêm cho MỘT đơn vị món + snapshot để lưu / in. {@code snapshot} null = không chọn gì. */
    record Resolved(int extraPoints, JsonNode snapshot) {
        static final Resolved NONE = new Resolved(0, null);
    }

    private PointOptionResolver() {}

    static Resolved resolve(String itemName, JsonNode optionGroups, JsonNode selection) {
        boolean hasGroups = optionGroups != null && optionGroups.isArray() && !optionGroups.isEmpty();
        boolean hasSelection = selection != null && !selection.isNull() && !(selection.isObject() && selection.isEmpty());

        if (!hasSelection) {
            // Không chọn gì: chỉ hợp lệ khi không có nhóm bắt buộc.
            if (hasGroups) {
                for (JsonNode group : optionGroups) {
                    if (group.path("required").asBoolean(false)) throw required(itemName, group);
                }
            }
            return Resolved.NONE;
        }
        if (!hasGroups) {
            throw new BusinessException("POINT_OPTIONS_INVALID", "\"%s\" has no options to choose.".formatted(itemName));
        }
        if (!selection.isObject()) {
            throw new BusinessException("POINT_OPTIONS_INVALID", "Options must be an object of groupId → choice ids.");
        }

        // Nhóm lạ trong request = client lệch bản danh mục (món vừa bị sửa) → báo lỗi thay vì lặng lẽ bỏ qua.
        Set<String> known = new HashSet<>();
        for (JsonNode group : optionGroups) known.add(group.path("id").asText());
        selection.fieldNames().forEachRemaining(id -> {
            if (!known.contains(id)) {
                throw new BusinessException("POINT_OPTIONS_INVALID", "Unknown option group \"%s\" for \"%s\".".formatted(id, itemName));
            }
        });

        long extra = 0;
        ArrayNode snapshot = JsonNodeFactory.instance.arrayNode();
        for (JsonNode group : optionGroups) {
            String groupId = group.path("id").asText();
            JsonNode picked = selection.path(groupId);
            int count = picked.isArray() ? picked.size() : 0;
            if (!picked.isMissingNode() && !picked.isArray()) {
                throw new BusinessException("POINT_OPTIONS_INVALID", "Choices of \"%s\" must be an array.".formatted(groupId));
            }
            if (count == 0) {
                if (group.path("required").asBoolean(false)) throw required(itemName, group);
                continue;
            }
            if (count > group.path("maxSelect").asInt(1)) {
                throw new BusinessException("POINT_OPTIONS_INVALID",
                        "Pick at most %d for \"%s\".".formatted(group.path("maxSelect").asInt(1), group.path("name").asText()));
            }

            ObjectNode groupSnap = snapshot.addObject();
            groupSnap.put("groupId", groupId);
            groupSnap.put("groupName", group.path("name").asText());
            ArrayNode choicesSnap = groupSnap.putArray("choices");
            Set<String> seen = new HashSet<>();
            for (JsonNode pick : picked) {
                String choiceId = pick.asText("");
                JsonNode choice = findChoice(group.path("choices"), choiceId);
                if (choice == null || !seen.add(choiceId)) {
                    throw new BusinessException("POINT_OPTIONS_INVALID",
                            "Invalid choice \"%s\" in \"%s\".".formatted(choiceId, group.path("name").asText()));
                }
                int choicePoints = choice.path("extraPoints").asInt(0);
                extra += choicePoints;
                ObjectNode c = choicesSnap.addObject();
                c.put("id", choiceId);
                c.put("name", choice.path("name").asText());
                c.put("extraPoints", choicePoints);
            }
        }
        if (extra > Integer.MAX_VALUE) {
            throw new BusinessException("POINT_AMOUNT_TOO_LARGE", "The points total is too large.");
        }
        return snapshot.isEmpty() ? Resolved.NONE : new Resolved((int) extra, snapshot);
    }

    private static JsonNode findChoice(JsonNode choices, String id) {
        for (JsonNode choice : choices) {
            if (choice.path("id").asText().equals(id)) return choice;
        }
        return null;
    }

    private static BusinessException required(String itemName, JsonNode group) {
        return new BusinessException("POINT_OPTIONS_REQUIRED",
                "Choose \"%s\" for \"%s\".".formatted(group.path("name").asText(), itemName));
    }
}
