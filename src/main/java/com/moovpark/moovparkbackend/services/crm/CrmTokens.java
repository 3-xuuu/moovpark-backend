package com.moovpark.moovparkbackend.services.crm;

import java.security.SecureRandom;
import java.util.HexFormat;

/** Sinh mã ngẫu nhiên dùng trong địa chỉ email. */
final class CrmTokens {

    private static final SecureRandom RANDOM = new SecureRandom();

    private CrmTokens() {
    }

    /**
     * Token trả lời nằm trong địa chỉ {@code r+<token>@reply...}: 128 bit ngẫu nhiên.
     *
     * <p>WHY hex chữ thường chứ không phải base64: token nằm trong địa chỉ email và máy chủ thư có quyền đổi hoa/thường
     * phần local-part. Base64 phân biệt hoa/thường nên token sẽ hỏng; hex chữ thường thì không.</p>
     */
    static String newReplyToken() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
