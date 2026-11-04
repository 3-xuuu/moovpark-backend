package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.CrmQuote;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.crm.CrmQuotePdfService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.TimeZone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PDF báo giá Phase D: endpoint admin trả application/pdf, nội dung vi/en đọc được, thiếu pháp nhân vẫn render bằng
 * sender identity. Test dùng JDBC dựng thẳng báo giá để không phụ thuộc luồng tạo/duyệt (đã có CrmQuoteIT).
 */
class CrmQuotePdfIT extends RoleAuditTestSupport {

    @Autowired JdbcTemplate jdbc;
    @Autowired CrmQuotePdfService quotePdfService;

    private User admin() {
        return user("pdf-admin", UserRole.SYSTEM_ADMIN);
    }

    private int quote(User creator) {
        return quote(creator, "PDF Center " + uid());
    }

    private int quote(User creator, String accountName) {
        String suffix = uid();
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id)
                VALUES (?, ?, 'DK', ?) RETURNING id
                """, Integer.class, accountName, "pdf-center-" + suffix, creator.getId());
        Integer dealId = jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value)
                VALUES (?, ?, 'DK', 'USD', 0) RETURNING id
                """, Integer.class, accountId, creator.getId());
        Integer planId = jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, "PDFP" + suffix.toUpperCase(), "PDF Plan " + suffix);
        String quoteNo = "Q-DK-2026-" + suffix.toUpperCase();
        Integer quoteId = jdbc.queryForObject("""
                INSERT INTO crm_quotes (deal_id, quote_no, quote_year, country, currency, discount_pct, subtotal, total,
                    valid_until, pricing_snapshot, status, created_by, note)
                VALUES (?, ?, 2026, 'DK', 'USD', 5, 200, 190, ?, '{}'::jsonb, 'DRAFT', ?, ?)
                RETURNING id
                """, Integer.class, dealId, quoteNo, LocalDate.now().plusDays(20), creator.getId(),
                "Điều khoản: thanh toán trước 50%.");
        jdbc.update("""
                INSERT INTO crm_quote_lines (quote_id, plan_id, plan_code, plan_name, billing_cycle, quantity,
                    unit_price, line_total, sort_order)
                VALUES (?, ?, ?, ?, 'MONTHLY', 1, 200, 200, 0)
                """, quoteId, planId, "PDFP" + suffix.toUpperCase(), "PDF Plan " + suffix);
        return quoteId;
    }

    private static String text(MvcResult result) throws Exception {
        try (PDDocument doc = PDDocument.load(result.getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(doc);
        }
    }

    @Test
    @DisplayName("Admin tải PDF en/vi: có số báo giá, khách, gói, tổng tiền; thiếu pháp nhân dùng sender identity")
    void adminDownloadsBilingualQuotePdf() throws Exception {
        User admin = admin();
        int quoteId = quote(admin);

        MvcResult en = mockMvc.perform(get("/api/admin/crm/quotes/" + quoteId + "/pdf?lang=en")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF))
                .andReturn();
        String enText = text(en);
        assertThat(enText).contains("QUOTATION").contains("PDF Plan").contains("190.00 USD")
                .contains("PDF Center").contains("Cong ty MoovPark Test");

        MvcResult vi = mockMvc.perform(get("/api/admin/crm/quotes/" + quoteId + "/pdf?lang=vi")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andReturn();
        String viText = text(vi);
        assertThat(viText).contains("BÁO GIÁ").contains("Tổng cộng").contains("190,00 USD")
                .contains("thanh toán trước");
    }

    @Test
    @DisplayName("PDF escape HTML và vẫn render khi deal không có người liên hệ")
    void pdfEscapesHtmlAndAllowsMissingContact() throws Exception {
        User admin = admin();
        int quoteId = quote(admin, "A & B <C>");

        MvcResult result = mockMvc.perform(get("/api/admin/crm/quotes/" + quoteId + "/pdf?lang=en")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andReturn();
        String text = text(result);
        assertThat(text).contains("A & B <C>");
    }

    @Test
    @DisplayName("PDF vẫn render khi thiếu account/contact (an toàn dữ liệu cũ)")
    void pdfRendersWhenAccountAndContactMissing() throws Exception {
        CrmQuote orphan = CrmQuote.builder()
                .id(9_999_999).dealId(9_999_999).quoteNo("Q-ORPHAN").country("DK").currency("USD")
                .discountPct(java.math.BigDecimal.ZERO).subtotal(java.math.BigDecimal.ZERO)
                .total(java.math.BigDecimal.ZERO).validUntil(LocalDate.now().plusDays(1))
                .status(com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus.DRAFT).build();
        byte[] pdf = quotePdfService.render(orphan, "en");
        try (PDDocument doc = PDDocument.load(pdf)) {
            assertThat(new PDFTextStripper().getText(doc)).contains("Q-ORPHAN");
        }
    }

    @Test
    @DisplayName("Ngày PDF đổi từ giờ server sang múi giờ thị trường (00:30 VN không in thành hôm trước)")
    void pdfIssueDateUsesMarketZone() throws Exception {
        TimeZone previous = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            CrmQuote quote = CrmQuote.builder()
                    .id(9_999_998).dealId(9_999_998).quoteNo("Q-DATE").country("VN").currency("VND")
                    .discountPct(java.math.BigDecimal.ZERO).subtotal(java.math.BigDecimal.ZERO)
                    .total(java.math.BigDecimal.ZERO).validUntil(LocalDate.of(2026, 11, 10))
                    .createdAt(LocalDateTime.of(2026, 11, 2, 17, 30))
                    .status(com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus.DRAFT).build();
            try (PDDocument doc = PDDocument.load(quotePdfService.render(quote, "vi"))) {
                assertThat(new PDFTextStripper().getText(doc)).contains("03/11/2026");
            }
        } finally {
            TimeZone.setDefault(previous);
        }
    }

    @Test
    @DisplayName("Vai trò ngoài CRM không tải được PDF báo giá")
    void outsiderCannotDownloadPdf() throws Exception {
        User admin = admin();
        int quoteId = quote(admin);
        User accountant = user("pdf-acct", UserRole.SYSTEM_ACCOUNTANT);

        mockMvc.perform(get("/api/admin/crm/quotes/" + quoteId + "/pdf")
                        .header("Authorization", bearer(accountant)))
                .andExpect(status().isForbidden());
    }
}
