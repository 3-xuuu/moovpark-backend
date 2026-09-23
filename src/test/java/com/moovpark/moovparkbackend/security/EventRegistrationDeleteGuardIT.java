package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

/**
 * Đợt F1 (23/09/2026) — {@code DELETE /api/event-registrations/{id}} trước đây:
 * không có {@code @PreAuthorize} riêng nào (chỉ URL-level {@code GUEST_EVENT_ROUTES}:
 * RECEPTION/CENTER/COMPLEX/PARTNER), và service xoá CONFIRMED thì tự động
 * {@code rejectInvoice} + giảm {@code currentBookings} RỒI xoá row — tự dọn dẹp để
 * hard-delete "thành công", không có đường nào chặn lại. FE
 * (event-registrations/registrations-client.tsx) còn tệ hơn bản registrations
 * thường: comment "// Always available: Delete." — hiện nút Xoá cho MỌI status kể
 * cả CONFIRMED, không có gate client nào.
 *
 * <p>Vá: hẹp còn owner-only (bỏ RECEPTION) + chặn CONFIRMED (403, dùng
 * {@code POST /{id}/cancel} thay thế — soft-cancel đã tồn tại sẵn, giảm counter
 * đúng cách, không đụng invoice). PENDING/REJECTED/CANCELLED không có invoice nào
 * gắn vào — hard-delete vẫn an toàn, không đổi hành vi.</p>
 */
class EventRegistrationDeleteGuardIT extends RoleAuditTestSupport {

    @Autowired EventRepository eventRepository;
    @Autowired EventRegistrationRepository eventRegistrationRepository;

    private Event eventOf(Partner root) {
        return eventRepository.save(Event.builder()
                .partnerId(root.getId())
                .title("F1 Event " + uid())
                .build());
    }

    private EventRegistration regWithStatus(Partner root, Event event, String status) {
        EventRegistration r = EventRegistration.builder()
                .eventId(event.getId())
                .partnerId(root.getId())
                .customerName("Khach " + uid())
                .customerPhone("0900000000")
                .status(status)
                .build();
        return eventRegistrationRepository.save(r);
    }

    @Test
    @DisplayName("RECEPTION xoá đăng ký CONFIRMED -> 403 (trước đây xoá được, tự reject invoice + xoá row)")
    void reception_deleteConfirmed_forbidden() throws Exception {
        Partner root = rootCenter("F1EvtA");
        User reception = staffOf(root, StaffRole.RECEPTION);
        Event event = eventOf(root);
        EventRegistration reg = regWithStatus(root, event, "CONFIRMED");

        MvcResult r = mockMvc.perform(delete("/api/event-registrations/" + reg.getId())
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xoá đăng ký CONFIRMED -> 403 (status guard chặn cả owner, phải dùng /cancel)")
    void owner_deleteConfirmed_forbiddenByStatusGuard() throws Exception {
        Partner root = rootCenter("F1EvtB");
        Event event = eventOf(root);
        EventRegistration reg = regWithStatus(root, event, "CONFIRMED");

        MvcResult r = mockMvc.perform(delete("/api/event-registrations/" + reg.getId())
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("RECEPTION xoá đăng ký PENDING -> 403 (hẹp còn owner-only, trước đây RECEPTION xoá được)")
    void reception_deletePending_forbiddenByRoleNarrowing() throws Exception {
        Partner root = rootCenter("F1EvtC");
        User reception = staffOf(root, StaffRole.RECEPTION);
        Event event = eventOf(root);
        EventRegistration reg = regWithStatus(root, event, "PENDING");

        MvcResult r = mockMvc.perform(delete("/api/event-registrations/" + reg.getId())
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xoá đăng ký PENDING -> vẫn được (chưa CONFIRMED, không invoice, không đổi hành vi)")
    void owner_deletePending_stillAllowed() throws Exception {
        Partner root = rootCenter("F1EvtD");
        Event event = eventOf(root);
        EventRegistration reg = regWithStatus(root, event, "PENDING");

        MvcResult r = mockMvc.perform(delete("/api/event-registrations/" + reg.getId())
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }
}
