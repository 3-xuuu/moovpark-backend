package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * LegalSection — 1 mục trong trang pháp lý ({@link LegalDoc}): 1 tiêu đề mục +
 * N gạch đầu dòng. Shape khớp ĐÚNG cấu trúc mà 3 trang privacy/refund/terms đang
 * render sẵn ({@code dict.standard.privacy.sections[]} phía FE) — cố ý không tổng
 * quát hoá thành khối tự do, để giao diện public giữ nguyên 100% (icon theo mục,
 * màu accent luân phiên, check bullet mỗi dòng).
 *
 * <p><b>WHY {@code id} uuid dù mảng đã có thứ tự?</b> → i18n cache khoá theo
 * {@code "<pageKey>.<sectionId>.header"}. Nếu khoá theo index, tenant chèn 1 mục
 * vào giữa sẽ làm MỌI mục phía sau lệch bản dịch (mục 2 nhận bản dịch của mục 1
 * cũ) — sai dữ liệu im lặng, không phải chỉ tốn quota. Cùng lý do
 * {@link ContentBlock} và {@link NavItem} đều mang id riêng.
 *
 * <p><b>Trade-off đã chấp nhận cho {@code items}:</b> từng gạch đầu dòng KHÔNG có
 * id riêng (khoá i18n là {@code "<pageKey>.<sectionId>.i<index>"}), nên chèn/xoá
 * 1 dòng giữa mục sẽ khiến các dòng sau đổi khoá ⇒ bị dịch lại. Đó là TỐN QUOTA
 * Azure, KHÔNG phải sai dữ liệu (diff so theo giá trị, dòng nào value đổi thì dịch
 * lại đúng nội dung mới của chính nó). Đổi lại: admin nhập 1 dòng = 1 ô text đơn
 * giản, không phải object có id — cân nhắc có chủ đích, không phải bỏ sót.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LegalSection {

    /** Id ổn định do FE sinh (uuid) — khoá i18n + khớp khi diff/sắp xếp lại. */
    private String id;

    /** Tiêu đề mục, vd "A. Quản lý Dữ liệu Cá nhân". */
    private String header;

    /** Các gạch đầu dòng trong mục. */
    private List<String> items;

    /** Bản sao nông — dùng khi áp i18n để KHÔNG mutate entity đang quản lý bởi JPA. */
    public LegalSection copy() {
        return new LegalSection(id, header, items == null ? null : new java.util.ArrayList<>(items));
    }
}
