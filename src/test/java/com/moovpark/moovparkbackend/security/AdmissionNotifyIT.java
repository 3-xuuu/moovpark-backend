package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.PlacementTestRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import com.moovpark.moovparkbackend.services.AdmissionReminderJob;
import com.moovpark.moovparkbackend.services.TenantClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.7 (migration V59): email cho lead khi đặt kiểm tra đầu vào / học thử và nhắc trước giờ.
 * Lead chưa có tài khoản app nên kênh duy nhất là email của lead.
 */
class AdmissionNotifyIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired LeadRepository leadRepository;
    @Autowired TrialBookingRepository trialBookingRepository;
    @Autowired PlacementTestRepository placementTestRepository;
    @Autowired AdmissionReminderJob reminderJob;
    @Autowired TenantClock clock;

    private final class Setup {
        final Partner root = rootCenter("AN" + uid());
        final User sales = staffOf(root, StaffRole.SALES);
        final String email = "lead" + uid().toLowerCase() + "@example.test";
        final Lead lead = leadWith(email);
        final Lead noEmail = leadWith(null);

        Lead leadWith(String mail) {
            Integer staffId = staffRepository.findByUserId(sales.getId()).orElseThrow().getId();
            return leadRepository.save(Lead.builder()
                    .partnerId(root.getId()).sourcePartnerId(root.getId()).assignedPartnerId(root.getId())
                    .assignedStaffId(staffId).parentName("Parent " + uid()).parentEmail(mail).childName("Child").build());
        }

        ClassEntity trialClass(String name) {
            ClassEntity c = classOf(root);
            c.setClassName(name);
            c.setCapacity(10);
            c.setAllowTrial(true);
            return classRepository.save(c);
        }

        /** Buổi bắt đầu sau {@code hours} giờ theo giờ của trung tâm (giờ treo tường). */
        ClassSchedule sessionIn(ClassEntity clazz, long hours) {
            LocalDateTime start = clock.now(root.getId()).plusHours(hours).withSecond(0).withNano(0);
            User teacher = teacherOf(root);
            ClassSchedule cs = scheduleOf(clazz, teacherIdOf(teacher), root.getId());
            cs.setDate(start.toLocalDate());
            cs.setStartTime(start.toLocalTime());
            cs.setEndTime(start.toLocalTime().plusHours(1));
            return classScheduleRepository.save(cs);
        }
    }

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private JsonNode json(MvcResult r) throws Exception {
        return JSON.readTree(body(r));
    }

    @Test
    @DisplayName("L3: đặt học thử → email xác nhận tới email của lead (tên lớp, ngày, giờ, trung tâm; HTML được escape); lead không có email thì không gửi")
    void trialBookingSendsAConfirmation() throws Exception {
        Setup s = new Setup();
        Mockito.reset(emailService);
        ClassEntity clazz = s.trialClass("Robotics <b>X</b>");
        ClassSchedule slot = s.sessionIn(clazz, 50);

        MvcResult ok = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + slot.getId() + "}");
        assertThat(ok.getResponse().getStatus()).as(body(ok)).isEqualTo(200);
        verify(emailService, times(1)).sendEmail(eq(s.email), anyString(), contains("Robotics &lt;b&gt;X&lt;/b&gt;"));
        verify(emailService).sendEmail(eq(s.email), anyString(), contains(slot.getDate().getDayOfMonth() < 10 ? "0" + slot.getDate().getDayOfMonth() : String.valueOf(slot.getDate().getDayOfMonth())));

        Mockito.reset(emailService);
        MvcResult silent = send(post("/api/admissions/leads/" + s.noEmail.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + slot.getId() + "}");
        assertThat(silent.getResponse().getStatus()).as(body(silent)).isEqualTo(200);
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("L3: nhắc học thử đúng một lần khi còn ≤ 24 giờ; buổi xa hơn, lượt đã huỷ, lead không có email → không gửi (lead không email vẫn được đánh dấu)")
    void trialReminderFiresOncePerBooking() throws Exception {
        Setup s = new Setup();
        ClassEntity clazz = s.trialClass("Kids A");
        ClassSchedule soon = s.sessionIn(clazz, 5);
        ClassSchedule far = s.sessionIn(clazz, 60);
        Lead farLead = s.leadWith(s.email);
        Lead cancelledLead = s.leadWith(s.email);
        int soonId = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + soon.getId() + "}")).get("id").asInt();
        int farId = json(send(post("/api/admissions/leads/" + farLead.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + far.getId() + "}")).get("id").asInt();
        int cancelledId = json(send(post("/api/admissions/leads/" + cancelledLead.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + soon.getId() + "}")).get("id").asInt();
        send(delete("/api/admissions/trial-bookings/" + cancelledId), s.sales, null);
        int noMailId = json(send(post("/api/admissions/leads/" + s.noEmail.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + soon.getId() + "}")).get("id").asInt();
        Mockito.reset(emailService);

        int sent = reminderJob.remind();
        assertThat(sent).isGreaterThanOrEqualTo(1);
        verify(emailService, times(1)).sendEmail(eq(s.email), anyString(), contains("Kids A"));
        assertThat(trialBookingRepository.findById(soonId).orElseThrow().getReminderSentAt()).isNotNull();
        assertThat(trialBookingRepository.findById(noMailId).orElseThrow().getReminderSentAt()).as("không email: đánh dấu để không quét lại").isNotNull();
        assertThat(trialBookingRepository.findById(farId).orElseThrow().getReminderSentAt()).as("còn xa").isNull();
        assertThat(trialBookingRepository.findById(cancelledId).orElseThrow().getStatus()).isEqualTo(TrialBookingStatus.CANCELLED);
        assertThat(trialBookingRepository.findById(cancelledId).orElseThrow().getReminderSentAt()).isNull();

        Mockito.reset(emailService);
        reminderJob.remind();
        verify(emailService, never()).sendEmail(eq(s.email), anyString(), anyString());
    }

    @Test
    @DisplayName("L3: đặt lịch kiểm tra đầu vào → email xác nhận; còn ≤ 24 giờ → nhắc một lần; dời giờ → nhắc lại theo giờ mới")
    void placementTestConfirmationAndReminder() throws Exception {
        Setup s = new Setup();
        Mockito.reset(emailService);
        String in5h = LocalDateTime.now().plusHours(5).withNano(0).toString();

        int testId = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + in5h + "\"}")).get("id").asInt();
        verify(emailService, times(1)).sendEmail(eq(s.email), anyString(), anyString());

        reminderJob.remind();
        assertThat(placementTestRepository.findById(testId).orElseThrow().getReminderSentAt()).isNotNull();
        verify(emailService, times(2)).sendEmail(eq(s.email), anyString(), anyString());
        reminderJob.remind();
        verify(emailService, times(2)).sendEmail(eq(s.email), anyString(), anyString());

        String later = LocalDateTime.now().plusHours(8).withNano(0).toString();
        MvcResult moved = send(put("/api/admissions/placement-tests/" + testId + "/schedule"), s.sales, "{\"scheduledAt\":\"" + later + "\"}");
        assertThat(moved.getResponse().getStatus()).as(body(moved)).isEqualTo(200);
        assertThat(placementTestRepository.findById(testId).orElseThrow().getReminderSentAt()).as("dời giờ → được nhắc lại").isNull();
        verify(emailService, times(3)).sendEmail(eq(s.email), anyString(), anyString());
        reminderJob.remind();
        verify(emailService, times(4)).sendEmail(eq(s.email), anyString(), anyString());
    }
}
