package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chuẩn hoá tên thành alias địa chỉ trả lời. */
class CrmReplyAliasServiceTest {

    @Test
    @DisplayName("Bỏ dấu tiếng Việt, đ thành d, ký tự lạ thành một dấu chấm")
    void slugVietnamese() {
        assertEquals("tran.thi.lan", CrmReplyAliasService.slug("Trần Thị Lan"));
        assertEquals("duong.van.dung", CrmReplyAliasService.slug("Đương Văn  Dũng"));
        assertEquals("lan.nguyen", CrmReplyAliasService.slug("  Lan_Nguyen!! "));
    }

    @Test
    @DisplayName("Tên không còn ký tự dùng được thì không có alias; tên dài bị cắt 40 ký tự")
    void slugEdgeCases() {
        assertNull(CrmReplyAliasService.slug("   "));
        assertNull(CrmReplyAliasService.slug("!!!"));
        assertNull(CrmReplyAliasService.slug(null));
        assertTrue(CrmReplyAliasService.slug("a".repeat(100)).length() <= 40);
    }

    @Test
    @DisplayName("Dạng hợp lệ: không chứa +, không bắt đầu hoặc kết thúc bằng dấu; tên chức năng bị giữ chỗ")
    void validPattern() {
        assertTrue(CrmReplyAliasService.VALID.matcher("lan.nguyen").matches());
        assertFalse(CrmReplyAliasService.VALID.matcher("r+0123").matches(), "không được trùng dạng token cũ");
        assertFalse(CrmReplyAliasService.VALID.matcher(".lan").matches());
        assertFalse(CrmReplyAliasService.VALID.matcher("l").matches());
        assertTrue(CrmReplyAliasService.RESERVED.contains("hello"));
        assertTrue(CrmReplyAliasService.RESERVED.contains("noreply"));
    }
}
