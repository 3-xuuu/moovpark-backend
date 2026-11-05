package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Xem trước brand kit: dựng thư mẫu bằng giá trị CHƯA lưu, qua đúng đường dựng của thư thật ({@link CrmTemplateRenderer}).
 * Tách khỏi {@link CrmBrandKitService} vì renderer đã phụ thuộc service đó: gộp lại sẽ thành vòng phụ thuộc.
 */
@Service
@RequiredArgsConstructor
public class CrmBrandPreviewService {

    public record Preview(String letterHtml, String newsletterHtml) {}

    private static final String SAMPLE_BODY = """
            # Xin chào {{contact_name|bạn}}

            Đây là thư mẫu để xem brand kit của **{{center_name|Trung tâm của bạn}}**. Chữ, link và khung bên dưới lấy màu từ cấu hình.

            1. Chọn chương trình phù hợp
            2. Đặt lịch học thử
            3. Nhận tư vấn miễn phí

            > Mẹo: thư có ít ảnh và ít liên kết thường vào hộp thư Chính của Gmail.

            > [event] Webinar thứ Năm lúc 19:00. [Đăng ký tham dự](https://example.com)
            """;

    private final CrmTemplateRenderer renderer;
    private final CrmBrandKitService brandKits;

    public Preview preview(String market, CrmBrandKitService.Input input) {
        CrmBrand brand = brandKits.draft(market, input);
        CrmContact sample = CrmContact.builder().centerName("Trung tâm Sao Mai").contactName("Chị Lan").province("Hà Nội")
                .country(market == null || "default".equalsIgnoreCase(market) ? null : market.toUpperCase()).build();
        var context = new CrmTemplateRenderer.Context("Nguyễn Minh", "Nguyễn Minh");
        String identity = brand.legalAddress() != null && !brand.legalAddress().isBlank() ? brand.legalAddress()
                : "Tên công ty, địa chỉ (nhập ở ô Địa chỉ pháp nhân)";
        String unsubscribe = "https://example.com/unsubscribe";

        String letter = renderer.renderWithBrand(brand, CrmTemplateLayout.LETTER, "Thư mẫu", SAMPLE_BODY, null, null, null,
                null, null, "vi", sample, null, null, context).html();
        String newsletter = renderer.renderWithBrand(brand, CrmTemplateLayout.NEWSLETTER, "Thư mẫu", SAMPLE_BODY,
                "Xem trước brand kit", null, null, "Đặt lịch tư vấn", brand.siteUrl(), "vi", sample, unsubscribe,
                identity, context).html();
        return new Preview(letter, newsletter);
    }
}
