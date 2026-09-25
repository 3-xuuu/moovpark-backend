package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiPoint;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.TargetVsActual;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.utils.SchoolReportI18n;
import com.moovpark.moovparkbackend.utils.SchoolReportI18n.Key;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Báo cáo tháng của cả trường → PDF (chủ trường bấm xuất từ school-web).
 *
 * <p>Không tính toán gì: mọi con số đã được {@code KpiServiceImpl} tính sẵn cho màn
 * hình. Đây thuần là một lớp trình bày — thêm chỉ số mới thì sửa KpiService, không
 * sửa ở đây.</p>
 *
 * <p>Bản thuần, không branding: chưa đọc logo/màu của tenant. Muốn thêm sau thì
 * {@link PdfRenderSupport#resolveImageSrc} đã sẵn sàng.</p>
 *
 * <p><b>Nhắc lại ràng buộc của renderer:</b> XHTML well-formed, không flexbox. Mọi
 * layout nhiều cột ở dưới đều là {@code <table>}, và mọi text đi qua {@link #esc}.</p>
 */
@Service
@RequiredArgsConstructor
public class SchoolReportPdfService {

    private static final String NAVY = "#0b1f3a";
    private static final String ACCENT = "#ff924e";
    private static final String DANGER = "#dc2626";

    /** Grouping tường minh: locale mặc định của server không xác định được. */
    private static final DecimalFormat NUM =
            new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));

    private static final DateTimeFormatter GENERATED_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PdfRenderSupport pdf;

    /**
     * Dữ liệu một bản báo cáo tháng. {@code overall} là tổng hợp cả node (staffId null);
     * {@code salesRows} đã sắp theo doanh thu; {@code trend} là N tháng liền trước, tháng
     * cuối cùng chính là {@code period}.
     */
    @Builder
    public record MonthlyReportData(
            String schoolName,
            String period,          // yyyy-MM
            int slaMinutes,
            KpiSummary overall,
            List<KpiSummary> salesRows,
            List<KpiPoint> trend
    ) {}

    public byte[] render(MonthlyReportData d) {
        return render(d, com.moovpark.moovparkbackend.utils.LanguageResolver.DEFAULT_LANG);
    }

    /** @param lang mã ngôn ngữ (vi/en/zh/th/id/ms/fr/es) — theo locale người xem bấm xuất. */
    public byte[] render(MonthlyReportData d, String lang) {
        return pdf.toPdf(buildHtml(d, lang), "school monthly report", null);
    }

    // ──────────────────────── HTML ────────────────────────

    private String buildHtml(MonthlyReportData d, String lang) {
        StringBuilder sb = new StringBuilder(8192);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\"/>");
        sb.append("<style>").append(styleCss()).append("</style></head><body>");

        appendHeader(sb, d, lang);
        appendKpiTiles(sb, d.overall(), lang);
        appendAttention(sb, d, lang);
        appendTargets(sb, d.overall().targets(), lang);
        appendSalesTable(sb, d.salesRows(), lang);
        appendTrend(sb, d.trend(), lang);
        appendFooter(sb, lang);

        sb.append("</body></html>");
        return sb.toString();
    }

    private void appendHeader(StringBuilder sb, MonthlyReportData d, String lang) {
        sb.append("<table class=\"hdr\"><tr>");
        sb.append("<td class=\"hdr-left\"><div class=\"banner\">").append(esc(t(lang, Key.BANNER))).append("</div></td>");
        sb.append("<td class=\"hdr-right\">");
        sb.append("<div class=\"school\">").append(esc(d.schoolName())).append("</div>");
        sb.append("<div class=\"period\">").append(esc(t(lang, Key.PERIOD))).append(" ")
          .append(esc(monthLabel(d.period()))).append("</div>");
        sb.append("</td></tr></table>");
    }

    /** Bốn ô chỉ số chính — đúng bộ đang hiện trên dashboard chủ trường. */
    private void appendKpiTiles(StringBuilder sb, KpiSummary s, String lang) {
        sb.append("<table class=\"tiles\"><tr>");
        appendTile(sb, t(lang, Key.LBL_CONVERT_RATE), s.convertRate() + "%",
                t(lang, Key.HINT_CONVERT, s.wonCount(), s.totalLeads()));
        appendTile(sb, t(lang, Key.LBL_REVENUE), NUM.format(nz(s.revenue())), t(lang, Key.HINT_REVENUE));
        appendTile(sb, t(lang, Key.LBL_RESPONSE), minutes(lang, s.avgResponseMinutes()),
                t(lang, Key.HINT_RESPONSE));
        appendTile(sb, t(lang, Key.LBL_ACTIVITY), NUM.format(s.activityCount()),
                t(lang, Key.HINT_ACTIVITY));
        sb.append("</tr></table>");
    }

    private void appendTile(StringBuilder sb, String label, String value, String hint) {
        sb.append("<td class=\"tile\">");
        sb.append("<div class=\"tile-label\">").append(esc(label)).append("</div>");
        sb.append("<div class=\"tile-value\">").append(esc(value)).append("</div>");
        sb.append("<div class=\"tile-hint\">").append(esc(hint)).append("</div>");
        sb.append("</td>");
    }

    /**
     * Ba con số nói "chỗ nào đang hỏng". Số 0 vẫn in ra chứ không ẩn: một bảng trống
     * và một bảng toàn số 0 trông giống nhau, nhưng chỉ cái sau là tin tốt.
     */
    private void appendAttention(StringBuilder sb, MonthlyReportData d, String lang) {
        KpiSummary s = d.overall();
        sb.append("<div class=\"sec-h\">").append(esc(t(lang, Key.SEC_ATTENTION))).append("</div>");
        sb.append("<div class=\"sla-note\">")
          .append(esc(t(lang, Key.SLA_NOTE, minutes(lang, d.slaMinutes())))).append("</div>");
        sb.append("<table class=\"tiles\"><tr>");
        appendAlertTile(sb, t(lang, Key.ALERT_LEAD_LATE), s.leadSlaBreaches());
        appendAlertTile(sb, t(lang, Key.ALERT_MSG_LATE), s.replySlaBreaches());
        appendAlertTile(sb, t(lang, Key.ALERT_AWAITING), s.awaitingReply());
        sb.append("<td class=\"tile empty\"></td>");
        sb.append("</tr></table>");
    }

    private void appendAlertTile(StringBuilder sb, String label, int count) {
        String cls = count > 0 ? "tile-value alert" : "tile-value ok";
        sb.append("<td class=\"tile\">");
        sb.append("<div class=\"tile-label\">").append(esc(label)).append("</div>");
        sb.append("<div class=\"").append(cls).append("\">").append(count).append("</div>");
        sb.append("</td>");
    }

    /** Chỉ tiêu vs thực đạt. Không có chỉ tiêu nào thì bỏ hẳn khối, không in bảng rỗng. */
    private void appendTargets(StringBuilder sb, List<TargetVsActual> targets, String lang) {
        if (targets == null || targets.isEmpty()) return;
        sb.append("<div class=\"sec-h\">").append(esc(t(lang, Key.SEC_TARGETS))).append("</div>");
        sb.append("<table class=\"tbl\">");
        sb.append("<tr><th class=\"l\">").append(esc(t(lang, Key.SEC_TARGETS))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_ACTUAL))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_TARGET))).append("</th>")
          .append("<th class=\"l bar-col\">").append(esc(t(lang, Key.COL_PROGRESS))).append("</th></tr>");
        for (TargetVsActual tv : targets) {
            Integer pct = tv.attainmentPct();
            sb.append("<tr>");
            sb.append("<td class=\"l\">").append(esc(metricLabel(lang, tv.metric()))).append("</td>");
            sb.append("<td class=\"r\">").append(esc(formatMetric(tv.metric(), tv.actual()))).append("</td>");
            sb.append("<td class=\"r\">").append(esc(formatMetric(tv.metric(), tv.target()))).append("</td>");
            sb.append("<td class=\"l bar-col\">").append(bar(lang, pct)).append("</td>");
            sb.append("</tr>");
        }
        sb.append("</table>");
    }

    /**
     * Thanh tiến độ. Vẽ bằng div lồng chứ không phải {@code <progress>}: renderer
     * không biết phần tử đó. Cắt bề rộng ở 100% để người vượt chỉ tiêu không đẩy vỡ
     * cột, nhưng con số phần trăm bên cạnh vẫn in đúng giá trị thật.
     */
    private String bar(String lang, Integer pct) {
        if (pct == null) return "<span class=\"muted\">" + esc(t(lang, Key.BAR_NOT_SET)) + "</span>";
        int w = Math.max(0, Math.min(pct, 100));
        String fill = pct >= 100 ? ACCENT : NAVY;
        return "<div class=\"bar\"><div class=\"bar-fill\" style=\"width:" + w + "%;background:" + fill + ";\"></div></div>"
                + "<span class=\"bar-pct\">" + pct + "%</span>";
    }

    private void appendSalesTable(StringBuilder sb, List<KpiSummary> rows, String lang) {
        sb.append("<div class=\"sec-h\">").append(esc(t(lang, Key.SEC_SALES))).append("</div>");
        if (rows == null || rows.isEmpty()) {
            sb.append("<div class=\"muted\">").append(esc(t(lang, Key.SALES_EMPTY))).append("</div>");
            return;
        }
        sb.append("<table class=\"tbl\">");
        sb.append("<tr><th class=\"c\">#</th>")
          .append("<th class=\"l\">").append(esc(t(lang, Key.COL_STAFF))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.LBL_REVENUE))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_WON))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_CONVERT))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_RESPONSE))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_SLA_LATE))).append("</th></tr>");
        int rank = 1;
        for (KpiSummary s : rows) {
            sb.append("<tr>");
            sb.append("<td class=\"c rank\">").append(rank++).append("</td>");
            sb.append("<td class=\"l\">").append(esc(s.staffName())).append("</td>");
            sb.append("<td class=\"r b\">").append(NUM.format(nz(s.revenue()))).append("</td>");
            sb.append("<td class=\"r\">").append(s.wonCount()).append("/").append(s.totalLeads()).append("</td>");
            sb.append("<td class=\"r\">").append(s.convertRate()).append("%</td>");
            sb.append("<td class=\"r\">").append(esc(minutes(lang, s.avgResponseMinutes()))).append("</td>");
            sb.append("<td class=\"r ").append(s.leadSlaBreaches() > 0 ? "alert" : "").append("\">")
              .append(s.leadSlaBreaches()).append("</td>");
            sb.append("</tr>");
        }
        sb.append("</table>");
    }

    /**
     * Biểu đồ doanh thu theo tháng, vẽ bằng thanh ngang tỉ lệ với tháng cao nhất.
     * Không dùng ảnh chart: sinh PNG server-side kéo theo cả một thư viện đồ hoạ cho
     * sáu con số.
     */
    private void appendTrend(StringBuilder sb, List<KpiPoint> trend, String lang) {
        if (trend == null || trend.isEmpty()) return;
        BigDecimal max = trend.stream()
                .map(p -> nz(p.revenue()))
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        sb.append("<div class=\"sec-h\">").append(esc(t(lang, Key.SEC_TREND, trend.size()))).append("</div>");
        sb.append("<table class=\"tbl\">");
        sb.append("<tr><th class=\"l\">").append(esc(t(lang, Key.COL_MONTH))).append("</th>")
          .append("<th class=\"l bar-col\">").append(esc(t(lang, Key.LBL_REVENUE))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_WON))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_LEAD))).append("</th>")
          .append("<th class=\"r\">").append(esc(t(lang, Key.COL_CONVERT))).append("</th></tr>");
        for (KpiPoint p : trend) {
            BigDecimal rev = nz(p.revenue());
            // max=0 (chưa có doanh thu tháng nào) → mọi thanh bằng 0, không chia cho 0.
            int w = max.signum() == 0 ? 0
                    : rev.multiply(BigDecimal.valueOf(100)).divide(max, 0, java.math.RoundingMode.HALF_UP).intValue();
            sb.append("<tr>");
            sb.append("<td class=\"l\">").append(esc(monthLabel(p.period()))).append("</td>");
            sb.append("<td class=\"l bar-col\">")
              .append("<div class=\"bar\"><div class=\"bar-fill\" style=\"width:").append(w)
              .append("%;background:").append(NAVY).append(";\"></div></div>")
              .append("<span class=\"bar-pct\">").append(NUM.format(rev)).append("</span>")
              .append("</td>");
            sb.append("<td class=\"r\">").append(p.wonCount()).append("</td>");
            sb.append("<td class=\"r\">").append(p.totalLeads()).append("</td>");
            sb.append("<td class=\"r\">").append(p.convertRate()).append("%</td>");
            sb.append("</tr>");
        }
        sb.append("</table>");
    }

    private void appendFooter(StringBuilder sb, String lang) {
        sb.append("<div class=\"foot\">")
          .append(esc(t(lang, Key.FOOTER, LocalDateTime.now().format(GENERATED_FMT))))
          .append("</div>");
    }

    private static String t(String lang, Key key, Object... args) {
        return SchoolReportI18n.t(lang, key, args);
    }

    // ──────────────────────── format ────────────────────────

    /** "2026-07" → "07/2026". Chuỗi lạ → trả nguyên (không nuốt lỗi thành rỗng). */
    private static String monthLabel(String period) {
        if (period == null || period.isBlank()) return "—";
        try {
            YearMonth ym = YearMonth.parse(period.trim());
            return String.format("%02d/%d", ym.getMonthValue(), ym.getYear());
        } catch (Exception e) {
            return period;
        }
    }

    /** null = kỳ này chưa có lượt nào để đo, KHÁC với 0 phút. */
    private static String minutes(String lang, Integer m) {
        if (m == null) return "—";
        if (m < 60) return m + " " + t(lang, Key.MIN_SUFFIX);
        return (m / 60) + "h" + (m % 60 > 0 ? String.format("%02d", m % 60) : "");
    }

    private static String metricLabel(String lang, String metric) {
        return switch (metric == null ? "" : metric) {
            case "WON_COUNT" -> t(lang, Key.METRIC_WON);
            case "REVENUE" -> t(lang, Key.LBL_REVENUE);
            case "CONVERT_RATE" -> t(lang, Key.LBL_CONVERT_RATE);
            default -> metric;
        };
    }

    /**
     * Định dạng theo TỪNG metric. WON_COUNT chạy qua bộ format tiền sẽ in "3 ₫" —
     * đúng lỗi đang có ở màn chi tiết nhân viên trên web.
     */
    private static String formatMetric(String metric, BigDecimal v) {
        if (v == null) return "—";
        return switch (metric == null ? "" : metric) {
            case "CONVERT_RATE" -> v.stripTrailingZeros().toPlainString() + "%";
            case "WON_COUNT" -> v.stripTrailingZeros().toPlainString();
            default -> NUM.format(v);
        };
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static String esc(String s) {
        return PdfRenderSupport.esc(s);
    }

    // ──────────────────────── CSS ────────────────────────

    private String styleCss() {
        return "@page{size:A4 portrait;margin:1.4cm;}"
                + "body{font-family:'DejaVu Sans',Arial,sans-serif;color:#1f2937;font-size:10.5px;margin:0;}"
                + ".hdr{width:100%;border-collapse:collapse;border-bottom:3px solid " + NAVY + ";margin-bottom:12px;}"
                + ".hdr td{vertical-align:bottom;padding-bottom:8px;}"
                + ".hdr-left{white-space:nowrap;}"
                + ".hdr-right{text-align:right;}"
                + ".banner{display:inline-block;white-space:nowrap;background:" + NAVY + ";color:#fff;font-size:17px;"
                + "font-weight:bold;letter-spacing:1px;padding:6px 14px;border-radius:5px;}"
                + ".school{font-size:14px;font-weight:bold;color:#111827;}"
                + ".period{font-size:11px;color:#6b7280;}"
                + ".sec-h{font-weight:bold;color:" + NAVY + ";border-bottom:1px solid #e5e7eb;"
                + "padding-bottom:3px;margin:16px 0 6px;font-size:11.5px;}"
                + ".sla-note{font-size:9.5px;color:#6b7280;margin-bottom:6px;}"
                + ".tiles{width:100%;border-collapse:separate;border-spacing:6px 0;table-layout:fixed;}"
                + ".tile{width:25%;border:1px solid #e5e7eb;border-radius:6px;padding:8px 10px;vertical-align:top;}"
                + ".tile.empty{border:none;}"
                + ".tile-label{font-size:9px;color:#6b7280;text-transform:uppercase;letter-spacing:.5px;}"
                + ".tile-value{font-size:19px;font-weight:bold;color:" + NAVY + ";margin:3px 0 2px;}"
                + ".tile-value.alert{color:" + DANGER + ";}"
                + ".tile-value.ok{color:#16a34a;}"
                + ".tile-hint{font-size:8.5px;color:#9ca3af;}"
                + ".tbl{width:100%;border-collapse:collapse;}"
                + ".tbl th{background:#f3f4f6;color:#374151;font-size:9px;text-transform:uppercase;"
                + "letter-spacing:.4px;padding:5px 6px;border-bottom:1px solid #e5e7eb;}"
                + ".tbl td{padding:5px 6px;border-bottom:1px solid #f3f4f6;}"
                + ".tbl .l{text-align:left;}.tbl .r{text-align:right;}.tbl .c{text-align:center;}"
                + ".tbl .b{font-weight:bold;}"
                + ".tbl .alert{color:" + DANGER + ";font-weight:bold;}"
                + ".rank{color:#9ca3af;font-weight:bold;width:24px;}"
                + ".bar-col{width:38%;}"
                + ".bar{display:inline-block;width:70%;height:8px;background:#f3f4f6;border-radius:4px;"
                + "vertical-align:middle;margin-right:6px;}"
                + ".bar-fill{height:8px;border-radius:4px;}"
                + ".bar-pct{font-size:9px;color:#6b7280;vertical-align:middle;}"
                + ".muted{color:#9ca3af;font-size:9.5px;}"
                + ".foot{margin-top:20px;padding-top:8px;border-top:1px solid #e5e7eb;"
                + "font-size:8.5px;color:#9ca3af;text-align:center;}";
    }
}
