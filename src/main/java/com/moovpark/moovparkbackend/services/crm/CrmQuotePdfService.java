package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmQuote;
import com.moovpark.moovparkbackend.models.CrmQuoteLine;
import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteLineRepository;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

/**
 * PDF báo giá (Phase D slice 2a), bản tiếng Việt hoặc tiếng Anh.
 *
 * <p>Header chỉ có logo MoovPark và chữ "BÁO GIÁ" kèm số (yêu cầu 06/11). Pháp nhân (tên, địa chỉ, MST) lấy từ
 * {@code app.crm.markets.<CC>.quoteEntity} và in nhỏ ở chân trang. Nước chưa khai báo pháp nhân vẫn phải in được:
 * fallback về {@code app.crm.mail.sender-identity} và ghi WARN, KHÔNG chặn tạo PDF. Thiếu địa chỉ/MST thì chỉ in phần
 * có dữ liệu — báo giá không được vỡ vì cấu hình thiếu một trường.</p>
 *
 * <p>Logo đọc từ classpath thành data URI: PDF tự chứa, không gọi mạng lúc render (giống chứng chỉ Academy). Logo theo
 * nước trong brand kit là URL ngoài nên không dùng ở đây.</p>
 *
 * <p>Mọi số lấy từ snapshot trên báo giá/dòng, không đọc lại {@code plan_pricing}. Nhờ vậy PDF tải lại sau khi admin
 * đổi giá vẫn đúng con số khách đã nhận.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmQuotePdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Cùng file logo với thư CRM (500x130). Null khi thiếu file: header rơi về chữ "MoovPark". */
    static final String LOGO_DATA_URI = PdfRenderSupport.classpathImageDataUri("/certificates/moovpark-logo.png");

    private final PdfRenderSupport pdf;
    private final CrmMarkets markets;
    private final CrmQuoteLineRepository lineRepository;
    private final CrmDealRepository dealRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmContactRepository contactRepository;

    @Value("${app.crm.mail.sender-identity:}")
    private String senderIdentity;

    public byte[] render(CrmQuote quote, String lang) {
        return pdf.toPdf(html(quote, lang), "crm quote", quote.getId());
    }

    /** Tách riêng để test/kiểm tra nội dung không cần dựng PDF. */
    String html(CrmQuote quote, String lang) {
        boolean vi = vietnamese(quote, lang);
        Labels l = vi ? Labels.VI : Labels.EN;
        List<CrmQuoteLine> lines = lineRepository.findByQuoteIdOrderBySortOrderAscIdAsc(quote.getId());
        CrmDeal deal = dealRepository.findById(quote.getDealId()).orElse(null);
        CrmAccount account = deal == null || deal.getAccountId() == null ? null
                : accountRepository.findById(deal.getAccountId()).orElse(null);
        CrmContact contact = deal == null || deal.getPrimaryContactId() == null ? null
                : contactRepository.findById(deal.getPrimaryContactId()).orElse(null);
        Seller seller = seller(quote);
        // Báo giá đã gửi đọc snapshot lúc gửi; tên khách đổi sau đó không làm bản khách đã nhận thay đổi.
        String accountName = snapshotValue(quote, "customer", "accountName");
        if (accountName == null) accountName = account == null ? "" : account.getName();
        String contactName = snapshotValue(quote, "customer", "contactName");
        if (contactName == null) contactName = contact == null ? "" : contact.getContactName();

        StringBuilder lineRows = new StringBuilder();
        int index = 1;
        for (CrmQuoteLine line : lines) {
            lineRows.append("<tr><td class='c'>").append(index++).append("</td><td>")
                    .append(esc(line.getPlanName()))
                    .append(line.getPlanCode() == null ? "" : "<br/><small>" + esc(line.getPlanCode()) + "</small>")
                    .append("</td><td>").append(esc(cycle(line.getBillingCycle(), vi)))
                    .append("</td><td class='c'>").append(line.getQuantity())
                    .append("</td><td class='n'>").append(money(line.getUnitPrice(), quote.getCurrency(), vi))
                    .append("</td><td class='n'>").append(money(line.getLineTotal(), quote.getCurrency(), vi))
                    .append("</td></tr>");
        }

        BigDecimal discountAmount = quote.getSubtotal().subtract(quote.getTotal());
        String discountValue = discountAmount.signum() == 0 ? money(BigDecimal.ZERO, quote.getCurrency(), vi)
                : "-" + money(discountAmount, quote.getCurrency(), vi);
        String discountLabel = l.discount + " " + quote.getDiscountPct().stripTrailingZeros().toPlainString() + "%";

        String note = quote.getNote() == null || quote.getNote().isBlank() ? ""
                : "<div class='note'><b>" + esc(l.note) + ":</b> " + esc(quote.getNote()) + "</div>";

        return """
                <html><head><meta charset="utf-8"/><style>
                @page{size:A4;margin:16mm 14mm}
                body{font-family:'DejaVu Sans';font-size:9.5pt;color:#111;line-height:1.35}
                h1{font-size:20pt;margin:0;text-align:right;color:#0b1f3a}
                .muted{color:#555}.small{font-size:8pt}.c{text-align:center}.n{text-align:right;white-space:nowrap}
                .head{width:100%%;border-collapse:collapse}.head td{vertical-align:top}
                .logo{width:46mm;height:auto}.wordmark{font-size:18pt;font-weight:bold;color:#074694}
                .stripe{width:100%%;border-collapse:collapse;margin-top:3mm}.stripe td{height:1.2mm;padding:0}
                .meta{width:100%%;border-collapse:collapse;margin:8mm 0 5mm}
                .meta td{padding:1.2mm 0;vertical-align:top}.meta td:first-child{color:#555;width:32mm}
                table.lines{width:100%%;border-collapse:collapse;margin-top:2mm}
                table.lines th{background:#eef9fb;border-bottom:1.5pt solid #0b1f3a;padding:2mm 1.5mm;text-align:left;font-size:8.5pt}
                table.lines td{border-bottom:0.5pt solid #ddd;padding:2mm 1.5mm;vertical-align:top}
                table.lines th.n,table.lines td.n{text-align:right}
                .totals{width:62%%;margin-left:38%%;border-collapse:collapse;margin-top:3mm}
                .totals td{padding:1.2mm 0}.totals td:last-child{text-align:right;white-space:nowrap}
                .totals .grand td{border-top:1.2pt solid #0b1f3a;font-weight:bold;font-size:12pt;padding-top:2mm}
                .note{border:0.8pt solid #cbd5e1;background:#f8fafc;padding:3mm;margin-top:6mm;font-size:9pt}
                .foot{margin-top:10mm;border-top:0.5pt solid #ccc;padding-top:2mm;font-size:8pt;color:#555;text-align:center}
                .foot b{color:#0b1f3a}
                </style></head><body>
                <table class='head'><tr>
                  <td>%s</td>
                  <td><h1>%s</h1><div class='muted n small'>%s</div></td>
                </tr></table>
                <table class='stripe'><tr><td style='width:50%%;background:#074694'></td><td style='width:30%%;background:#50cddf'></td><td style='width:20%%;background:#ff924e'></td></tr></table>

                <table class='meta'>
                  <tr><td>%s</td><td><b>%s</b></td></tr>
                  <tr><td>%s</td><td>%s</td></tr>
                  <tr><td>%s</td><td>%s</td></tr>
                  <tr><td>%s</td><td>%s</td></tr>
                  <tr><td>%s</td><td>%s</td></tr>
                </table>

                <table class='lines'>
                  <thead><tr><th class='c'>%s</th><th>%s</th><th>%s</th><th class='c'>%s</th><th class='n'>%s</th><th class='n'>%s</th></tr></thead>
                  <tbody>%s</tbody>
                </table>

                <table class='totals'>
                  <tr><td>%s</td><td>%s</td></tr>
                  <tr><td>%s</td><td>%s</td></tr>
                  <tr class='grand'><td>%s</td><td>%s</td></tr>
                </table>
                %s
                <div class='foot'>%s<div>%s</div></div>
                </body></html>
                """.formatted(
                logo(),
                esc(l.title),
                esc(quote.getQuoteNo()),
                esc(l.quoteNo), esc(quote.getQuoteNo()),
                esc(l.date), esc(issueDate(quote)),
                esc(l.customer), esc(accountName),
                esc(l.contact), esc(contactName),
                esc(l.validUntil), esc(quote.getValidUntil() == null ? "" : DATE.format(quote.getValidUntil())),
                esc(l.no), esc(l.plan), esc(l.cycle), esc(l.qty), esc(l.unitPrice), esc(l.amount),
                lineRows.toString(),
                esc(l.subtotal), money(quote.getSubtotal(), quote.getCurrency(), vi),
                esc(discountLabel), discountValue,
                esc(l.total), money(quote.getTotal(), quote.getCurrency(), vi),
                note,
                sellerLine(seller, l),
                esc(l.footer));
    }

    /** Logo (XHTML phải tự đóng thẻ img). Thiếu file thì in chữ để header không trống. */
    private static String logo() {
        return LOGO_DATA_URI == null ? "<span class='wordmark'>MoovPark</span>"
                : "<img class='logo' src='" + LOGO_DATA_URI + "' alt='MoovPark'/>";
    }

    /** Dòng pháp nhân ở chân trang: tên đậm, sau đó địa chỉ và MST nếu có. */
    private static String sellerLine(Seller seller, Labels l) {
        StringBuilder line = new StringBuilder("<b>").append(esc(seller.name())).append("</b>");
        if (seller.address() != null) line.append(" · ").append(esc(seller.address()));
        if (seller.taxId() != null) line.append(" · ").append(esc(l.taxId)).append(": ").append(esc(seller.taxId()));
        return line.toString();
    }

    /** Ngôn ngữ: ưu tiên tham số {@code lang}, không có thì locale của thị trường báo giá, cuối cùng là tiếng Anh. */
    private boolean vietnamese(CrmQuote quote, String lang) {
        String code = lang;
        if (code == null || code.isBlank()) {
            CrmMarkets.Market market = markets.forCountry(quote.getCountry());
            // Nước chưa khai báo thị trường rơi về thị trường mặc định; đừng mặc định in tiếng Việt cho khách nước ngoài.
            code = market.configured() ? market.locale() : "en";
        }
        return code != null && code.toLowerCase(Locale.ROOT).startsWith("vi");
    }

    private Seller seller(CrmQuote quote) {
        Map<String, Object> snapshot = quote.getDocumentSnapshot();
        if (snapshot != null && snapshot.get("seller") instanceof Map<?, ?> raw) {
            String name = text(raw.get("name"));
            if (name != null) {
                return new Seller(name, text(raw.get("address")), text(raw.get("taxId")));
            }
        }
        String country = quote.getCountry();
        CrmMarkets.Market market = markets.forCountry(country);
        CrmProperties.QuoteEntity entity = market.configured() ? market.quoteEntity() : null;
        if (entity != null && entity.name() != null && !entity.name().isBlank()) {
            return new Seller(entity.name(), blankToNull(entity.address()), blankToNull(entity.taxId()));
        }
        // Thiếu pháp nhân không được chặn báo giá: dùng danh tính người gửi đã cấu hình cho mail, chỉ in những gì có.
        log.warn("CRM quote PDF: chưa cấu hình app.crm.markets.{}.quoteEntity, dùng APP_CRM_SENDER_IDENTITY làm pháp nhân",
                country);
        String fallback = senderIdentity == null || senderIdentity.isBlank() ? "MoovPark" : senderIdentity;
        return new Seller(fallback, null, null);
    }

    private static String snapshotValue(CrmQuote quote, String section, String key) {
        Map<String, Object> snapshot = quote.getDocumentSnapshot();
        if (snapshot == null) return null;
        Object raw = snapshot.get(section);
        if (!(raw instanceof Map<?, ?> map)) return null;
        return text(map.get(key));
    }

    private static String text(Object value) {
        if (value == null) return null;
        String s = value.toString();
        return s.isBlank() ? null : s;
    }

    /**
     * Ngày in báo giá: bản đã gửi dùng {@code issuedOn} trong document_snapshot (ngày CRM lúc gửi). Bản nháp/preview
     * chuyển {@code createdAt} từ giờ server sang múi giờ thị trường, tránh quote 00:30 VN bị in thành hôm trước.
     */
    private String issueDate(CrmQuote quote) {
        Map<String, Object> snapshot = quote.getDocumentSnapshot();
        String snap = snapshot == null ? null : text(snapshot.get("issuedOn"));
        if (snap != null) {
            try {
                return DATE.format(LocalDate.parse(snap));
            } catch (RuntimeException ignored) {
                // snapshot cũ/hỏng: rơi về createdAt bên dưới
            }
        }
        if (quote.getCreatedAt() == null) return "";
        ZoneId zone = markets.forCountry(quote.getCountry()).calendar().zone();
        return DATE.format(quote.getCreatedAt().atZone(ZoneId.systemDefault()).withZoneSameInstant(zone).toLocalDate());
    }

    private static String cycle(CrmBillingCycle cycle, boolean vi) {
        if (cycle == null) return "";
        return cycle == CrmBillingCycle.YEARLY ? (vi ? "Năm" : "Yearly") : (vi ? "Tháng" : "Monthly");
    }

    /**
     * Tiền trên báo giá đã ở đơn vị chính (VND đồng, USD đô-la): chỉ định dạng, không đổi đơn vị. Nguồn plan_pricing
     * dùng cent cho USD nhưng service đã đổi về USD lúc chốt giá.
     */
    private static String money(BigDecimal amount, String currency, boolean vi) {
        if (amount == null) return "";
        boolean vnd = "VND".equalsIgnoreCase(currency);
        NumberFormat format = NumberFormat.getNumberInstance(vi ? Locale.forLanguageTag("vi-VN") : Locale.US);
        format.setMinimumFractionDigits(vnd ? 0 : 2);
        format.setMaximumFractionDigits(vnd ? 0 : 2);
        return format.format(amount) + " " + (currency == null ? "" : currency);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record Seller(String name, String address, String taxId) {}

    private record Labels(String title, String quoteNo, String date, String customer, String contact, String deal,
                          String validUntil, String no, String plan, String cycle, String qty, String unitPrice,
                          String amount, String subtotal, String discount, String total, String note, String taxId,
                          String footer) {

        static final Labels VI = new Labels("BÁO GIÁ", "Số báo giá", "Ngày", "Khách hàng", "Người liên hệ", "Cơ hội",
                "Hiệu lực đến", "STT", "Gói", "Chu kỳ", "SL", "Đơn giá", "Thành tiền", "Tạm tính", "Chiết khấu",
                "Tổng cộng", "Ghi chú", "MST", "Vui lòng liên hệ người phụ trách nếu cần làm rõ.");

        static final Labels EN = new Labels("QUOTATION", "Quote no.", "Date", "Customer", "Contact", "Deal",
                "Valid until", "No.", "Plan", "Billing", "Qty", "Unit price", "Amount", "Subtotal", "Discount",
                "Total", "Note", "Tax ID", "Please contact your account manager for clarification.");
    }
}
