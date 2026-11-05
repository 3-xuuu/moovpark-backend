package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.services.crm.CrmBlocks.Block;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mẫu khung BLOCKS: lưu, đọc lại, nhân bản, xem trước, và các luật loại mẫu. */
@SpringBootTest
@ActiveProfiles("test")
class CrmTemplateBlocksIT {

    @Autowired CrmTemplateService templateService;

    private static Block text(String md) {
        return new Block("text", Map.of("markdown", md), null);
    }

    private static SaveTemplate save(CrmTemplateKind kind, CrmTemplateLayout layout, List<Block> blocks) {
        return new SaveTemplate("Khối " + UUID.randomUUID().toString().substring(0, 8), kind, "Tiêu đề", "placeholder", layout,
                "vi", null, null, null, null, null, null, null, blocks);
    }

    @Test
    @DisplayName("Lưu mẫu BLOCKS: khối được kiểm và lưu, bodyMarkdown suy từ khối, đọc và nhân bản giữ nguyên khối")
    void saveReadDuplicate() {
        var blocks = List.of(new Block("heading", Map.of("text", "  Chào bạn  "), null), text("Nội dung chính"),
                new Block("button", Map.of("label", "Đăng ký", "url", "https://example.com/go"), null));

        var saved = templateService.create(save(CrmTemplateKind.CAMPAIGN, CrmTemplateLayout.BLOCKS, blocks), 1);

        assertEquals(CrmTemplateLayout.BLOCKS, saved.layout());
        assertEquals(3, saved.blocks().size());
        assertEquals("Chào bạn", saved.blocks().get(0).props().get("text"), "đã chuẩn hoá");
        assertTrue(saved.bodyMarkdown().contains("Chào bạn") && saved.bodyMarkdown().contains("Nội dung chính")
                && saved.bodyMarkdown().contains("Đăng ký"), "bodyMarkdown suy từ khối, không lấy giá trị client gửi: " + saved.bodyMarkdown());

        var copy = templateService.duplicate(saved.id(), 1);
        assertEquals(saved.blocks(), copy.blocks());
    }

    @Test
    @DisplayName("Đổi từ BLOCKS về NEWSLETTER thì xoá khối")
    void switchingLayoutClearsBlocks() {
        var saved = templateService.create(save(CrmTemplateKind.CAMPAIGN, CrmTemplateLayout.BLOCKS, List.of(text("x"))), 1);
        var back = templateService.update(saved.id(), new SaveTemplate(saved.name(), CrmTemplateKind.CAMPAIGN, "Tiêu đề", "Thân",
                CrmTemplateLayout.NEWSLETTER, "vi", null, null, null, null, null, null, saved.revision(), null));

        assertNull(back.blocks());
        assertEquals("Thân", back.bodyMarkdown());
    }

    @Test
    @DisplayName("Luật: BLOCKS chỉ cho mẫu chiến dịch, không để trống, khối sai bị từ chối")
    void rules() {
        assertThrows(BusinessException.class, () -> templateService.create(save(CrmTemplateKind.ONE_TO_ONE, CrmTemplateLayout.BLOCKS, List.of(text("x"))), 1));
        assertThrows(BusinessException.class, () -> templateService.create(save(CrmTemplateKind.CAMPAIGN, CrmTemplateLayout.BLOCKS, List.of()), 1));
        assertThrows(BusinessException.class, () -> templateService.create(save(CrmTemplateKind.CAMPAIGN, CrmTemplateLayout.BLOCKS, null), 1));
        assertThrows(BusinessException.class, () -> templateService.create(save(CrmTemplateKind.CAMPAIGN, CrmTemplateLayout.BLOCKS,
                List.of(new Block("image", Map.of("url", "http://insecure.example/a.png"), null))), 1));
    }

    @Test
    @DisplayName("Xem trước dựng từ khối đang soạn (chưa lưu) và có chân thư huỷ đăng ký của chiến dịch")
    void previewFromUnsavedBlocks() {
        var out = templateService.preview(new PreviewTemplate("Tiêu đề", "placeholder", null, CrmTemplateLayout.BLOCKS, "vi", null, null,
                null, null, null, CrmTemplateKind.CAMPAIGN, List.of(text("Xin chào **{{contact_name|bạn}}**"))), 1, CrmScope.global(1));

        assertTrue(out.html().contains("Xin chào"), out.html());
        assertTrue(out.html().contains("unsubscribe") || out.html().contains("Huỷ đăng ký"), "chân thư chiến dịch");
        assertThrows(BusinessException.class, () -> templateService.preview(new PreviewTemplate("Tiêu đề", "placeholder", null,
                CrmTemplateLayout.BLOCKS, "vi", null, null, null, null, null, CrmTemplateKind.CAMPAIGN,
                List.of(new Block("hack", Map.of(), null))), 1, CrmScope.global(1)));
    }
}
