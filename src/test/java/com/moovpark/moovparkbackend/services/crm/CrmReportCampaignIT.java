package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.CampaignReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignCountry;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignTop;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Báo cáo chiến dịch 3 tầng (Phase 6 slice 2): parity với báo cáo Q.3, nước UNKNOWN chỉ GLOBAL thấy, và phạm vi sales chỉ
 * tính người nhận của chính họ.
 */
class CrmReportCampaignIT extends CrmScopeTestSupport {

    private static final LocalDate MAR_1 = LocalDate.of(2026, 3, 1);
    private static final LocalDate MAR_31 = LocalDate.of(2026, 3, 31);
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 3, 10, 9, 0);

    @Autowired CrmReportService reportService;
    @Autowired CrmCampaignReportService campaignReportService;

    private Integer campaign(User creator, String country) {
        Integer templateId = jdbc.queryForObject("INSERT INTO crm_templates (name, kind, subject, body_markdown, "
                + "created_by_user_id) VALUES (?, 'CAMPAIGN', 's', 'b', ?) RETURNING id", Integer.class,
                "rp2-" + uid(), creator.getId());
        return jdbc.queryForObject("INSERT INTO crm_campaigns (name, template_id, filters, status, created_by_user_id, "
                + "country) VALUES (?, ?, '{}', 'DONE', ?, ?) RETURNING id", Integer.class, "rp2-" + uid(), templateId,
                creator.getId(), country);
    }

    /**
     * Một thư trong chiến dịch. Các mốc mở/bấm/trả lời/huỷ đặt cùng ngày để parity không phụ thuộc kỳ.
     */
    private void message(Integer contactId, Integer campaignId, String status, Integer sender, boolean delivered,
                         boolean opened, boolean clicked, boolean replied, boolean unsubscribed, LocalDateTime sentAt) {
        jdbc.update("INSERT INTO crm_messages (contact_id, campaign_id, direction, status, from_address, subject, "
                        + "sent_by_user_id, sent_at, created_at, delivered_at, opened_at, clicked_at, replied_at, "
                        + "unsubscribed_at) VALUES (?, ?, 'OUT', ?, 'a@b.c', 's', ?, ?, ?, ?, ?, ?, ?, ?)",
                contactId, campaignId, status, sender, ts(sentAt), ts(sentAt), delivered ? ts(sentAt) : null,
                opened ? ts(sentAt.plusMinutes(5)) : null, clicked ? ts(sentAt.plusMinutes(6)) : null,
                replied ? ts(sentAt.plusMinutes(7)) : null, unsubscribed ? ts(sentAt.plusMinutes(8)) : null);
    }

    private static java.sql.Timestamp ts(LocalDateTime value) {
        return value == null ? null : java.sql.Timestamp.valueOf(value);
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 3, day, hour, 0);
    }

    private static CampaignTop topFor(CrmReportResponses.CampaignReport report, Integer campaignId) {
        return report.top().stream().filter(t -> campaignId.equals(t.campaignId())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Parity Q.3: cùng thư, cùng định nghĩa sent/received/opened/clicked/replied/bounced/complained/unsubscribed")
    void campaignCountsMatchSingleCampaignReport() {
        User rep = user("Rep campaign", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        String tag = "cp" + uid();
        Integer a = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer b = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer c = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer queued = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer campaignId = campaign(rep, "VN");

        message(a, campaignId, "DELIVERED", rep.getId(), true, true, true, true, false, WHEN);
        message(b, campaignId, "BOUNCED", rep.getId(), false, false, false, false, true, WHEN.plusMinutes(1));
        message(c, campaignId, "COMPLAINED", rep.getId(), false, false, false, false, false, WHEN.plusMinutes(2));
        message(queued, campaignId, "QUEUED", rep.getId(), false, false, false, false, false, WHEN.plusMinutes(3));

        CampaignReport q3 = campaignReportService.report(campaignId);
        var report = reportService.campaigns(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), "VN", 10, "DAY");
        CampaignTop row = topFor(report, campaignId);

        assertEquals(q3.counts().sent(), row.counts().sent());
        assertEquals(q3.counts().received(), row.counts().delivered());
        assertEquals(q3.counts().opened(), row.counts().opened());
        assertEquals(q3.counts().clicked(), row.counts().clicked());
        assertEquals(q3.counts().replied(), row.counts().replied());
        assertEquals(q3.counts().bounced(), row.counts().bounced());
        assertEquals(q3.counts().complained(), row.counts().complained());
        assertEquals(q3.counts().unsubscribed(), row.counts().unsubscribed());
        assertEquals(3, row.counts().sent());
        assertEquals(2, row.counts().delivered());
        assertEquals(2.0 / 3, row.rates().delivery().rate(), 1e-9);
        assertEquals(0.5, row.rates().open().rate(), 1e-9, "mở / đã nhận");
        assertEquals(1.0 / 3, row.rates().bounce().rate(), 1e-9, "bounce / đã gửi");
        assertEquals(q3.rates().received(), row.rates().delivery().rate());
        assertEquals(q3.rates().opened(), row.rates().open().rate());
        assertEquals(1, row.counts().campaigns());
    }

    @Test
    @DisplayName("Chiến dịch cũ country NULL: GLOBAL thấy UNKNOWN, sales/giám đốc nước không thấy")
    void nullCountryIsUnknownOnlyForGlobal() {
        User rep = user("Rep null country", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        User admin = user("Admin campaign", UserRole.SYSTEM_ADMIN);
        Integer contactId = contact("cp" + uid(), "VN", "Hà Nội", rep.getId());
        Integer campaignId = campaign(rep, null);
        message(contactId, campaignId, "DELIVERED", rep.getId(), true, false, false, false, false, WHEN);

        var repReport = reportService.campaigns(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null, 10, "DAY");
        assertEquals(0, repReport.totals().sent(), "sales không thấy chiến dịch không rõ nước");
        assertTrue(repReport.byCountry().stream().noneMatch(c -> "UNKNOWN".equals(c.country())));

        var global = reportService.campaigns(admin, guard.scopeOf(admin), MAR_1, MAR_31, null, null, 100, "DAY");
        CampaignCountry unknown = global.byCountry().stream().filter(c -> "UNKNOWN".equals(c.country()))
                .findFirst().orElseThrow();
        assertTrue(unknown.counts().sent() >= 1);
        assertTrue(global.top().stream().anyMatch(t -> campaignId.equals(t.campaignId())
                && "UNKNOWN".equals(t.country())));
    }

    @Test
    @DisplayName("Phạm vi sales: mỗi người chỉ đếm người nhận của mình; giám đốc nước đếm cả hai")
    void salesOnlyCountsOwnRecipients() {
        User repA = user("Rep A campaign", UserRole.SYSTEM_SALES);
        User repB = user("Rep B campaign", UserRole.SYSTEM_SALES);
        User director = user("Director campaign", UserRole.SYSTEM_SALES);
        territory(repA, "VN", UserRole.SYSTEM_SALES, false);
        territory(repB, "VN", UserRole.SYSTEM_SALES, false);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        Integer contactA = contact("cp" + uid(), "VN", "Hà Nội", repA.getId());
        Integer contactB = contact("cp" + uid(), "VN", "Hà Nội", repB.getId());
        Integer campaignId = campaign(repA, "VN");
        message(contactA, campaignId, "DELIVERED", repA.getId(), true, false, false, false, false, WHEN);
        message(contactB, campaignId, "DELIVERED", repB.getId(), true, false, false, false, false, WHEN.plusMinutes(1));

        CampaignTop a = topFor(reportService.campaigns(repA, guard.scopeOf(repA), MAR_1, MAR_31, null, null, 10, "DAY"),
                campaignId);
        CampaignTop b = topFor(reportService.campaigns(repB, guard.scopeOf(repB), MAR_1, MAR_31, null, null, 10, "DAY"),
                campaignId);
        CampaignTop all = topFor(reportService.campaigns(director, guard.scopeOf(director), MAR_1, MAR_31, null, null,
                10, "DAY"), campaignId);
        assertEquals(1, a.counts().sent());
        assertEquals(1, b.counts().sent());
        assertEquals(2, all.counts().sent());

        var otherOwner = reportService.campaigns(repA, guard.scopeOf(repA), MAR_1, MAR_31, repB.getId(), null, 10, "DAY");
        assertEquals(0, otherOwner.totals().sent(), "filter owner không vượt phạm vi");
        assertTrue(otherOwner.top().isEmpty());
    }

    @Test
    @DisplayName("Kỳ trước, delta, top N và series: mẫu 0 trả tỷ lệ null")
    void previousDeltaTopAndSeries() {
        User rep = user("Rep campaign period", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer contactId = contact("cp" + uid(), "VN", "Hà Nội", rep.getId());
        Integer campaignId = campaign(rep, "VN");
        message(contactId, campaignId, "DELIVERED", rep.getId(), true, true, true, false, false, WHEN);

        var report = reportService.campaigns(rep, guard.scopeOf(rep), LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 10),
                rep.getId(), null, 10, "DAY");
        assertEquals(1, report.totals().campaigns());
        assertEquals(1, report.totals().sent());
        assertEquals(1, report.totals().delivered());
        assertEquals(1, report.totals().opened());
        assertEquals(1, report.totals().clicked());
        assertEquals(0.0, report.rates().reply().rate(), 1e-9, "0 trả lời / 1 đã nhận");
        assertEquals(0, report.rates().reply().part());
        assertEquals(1, report.rates().reply().whole());
        assertEquals(0, report.previous().sent());
        assertEquals(1, report.deltas().sent().absolute());
        assertNull(report.deltas().sent().percent());
        assertEquals(1, report.series().size());
        assertEquals(1, report.series().get(0).counts().sent());
        assertEquals(1, report.top().size());

        var empty = reportService.campaigns(rep, guard.scopeOf(rep), LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 1),
                rep.getId(), null, 10, "DAY");
        assertEquals(0, empty.totals().sent());
        assertNull(empty.rates().delivery().rate());
        assertTrue(empty.top().isEmpty());
        assertEquals(0, empty.byCountry().size());
        assertFalse(empty.series().isEmpty(), "series vẫn có điểm 0 cho ngày không có thư");
    }

    @Test
    @DisplayName("Series WEEK/MONTH gom đúng bucket; limit ngoài 1..100 bị từ chối")
    void seriesGranularityAndLimitValidation() {
        User rep = user("Rep campaign series", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer contactId = contact("cp" + uid(), "VN", "Hà Nội", rep.getId());
        Integer contact2 = contact("cp" + uid(), "VN", "Hà Nội", rep.getId());
        Integer campaignId = campaign(rep, "VN");
        message(contactId, campaignId, "DELIVERED", rep.getId(), true, false, false, false, false, at(2, 9));
        message(contact2, campaignId, "DELIVERED", rep.getId(), true, false, false, false, false, at(10, 9));

        var week = reportService.campaigns(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null, 10, "WEEK");
        assertEquals("WEEK", week.granularity());
        assertEquals(2, week.series().stream().mapToLong(p -> p.counts().sent()).sum());
        assertEquals(1, week.series().stream().filter(p -> LocalDate.of(2026, 3, 2).equals(p.bucket()))
                .findFirst().orElseThrow().counts().sent());
        assertEquals(1, week.series().stream().filter(p -> LocalDate.of(2026, 3, 9).equals(p.bucket()))
                .findFirst().orElseThrow().counts().sent());

        var month = reportService.campaigns(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null, 10, "MONTH");
        assertEquals(1, month.series().size());
        assertEquals(LocalDate.of(2026, 3, 1), month.series().get(0).bucket());
        assertEquals(2, month.series().get(0).counts().sent());

        assertEquals(1, reportService.campaigns(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null, 1, "DAY")
                .top().size());
        for (Integer bad : new Integer[]{0, 101}) {
            BusinessException e = assertThrows(BusinessException.class,
                    () -> reportService.campaigns(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null, bad, "DAY"));
            assertEquals("CRM_REPORT_LIMIT_INVALID", e.getErrorCode());
        }
    }
}
