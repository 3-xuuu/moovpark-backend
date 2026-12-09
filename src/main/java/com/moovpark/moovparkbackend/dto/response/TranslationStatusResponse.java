package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Trạng thái dịch của một phạm vi (tenant hoặc hệ thống) cho trang cấu hình ngôn ngữ.
 *
 * @param sourceLang       ngôn ngữ nguồn của tenant; null với phạm vi hệ thống (mỗi khoá Academy có nguồn riêng)
 * @param requiresApproval tenant bật cổng duyệt: bản dịch mới vào hàng chờ duyệt thay vì hiển thị ngay
 * @param languages        đủ 8 ngôn ngữ hỗ trợ, theo thứ tự cố định
 * @param activeJob        job đang chạy/chờ, null nếu rảnh: FE tiếp tục poll nó khi admin mở lại trang giữa chừng
 * @param lastJob          job gần nhất (kể cả đã xong) để hiện kết quả lần dịch trước
 */
public record TranslationStatusResponse(
        String sourceLang,
        boolean requiresApproval,
        List<LangStatus> languages,
        TranslationJobResponse activeJob,
        TranslationJobResponse lastJob
) {
    /**
     * @param total   số field cần có bản dịch ngôn ngữ này (field viết bằng chính ngôn ngữ này không tính)
     * @param missing chưa có bản dịch
     * @param stale   có bản dịch nhưng bản gốc đã đổi sau đó (trang public vẫn hiện bản cũ)
     * @param fresh   đã dịch và còn khớp bản gốc
     * @param enabled ngôn ngữ đang bật cho khách (bộ chuyển ngôn ngữ trang public)
     * @param source  ngôn ngữ nguồn của tenant: không có gì để dịch
     */
    public record LangStatus(String lang, boolean enabled, boolean source, int total, int missing, int stale, int fresh) {}
}
