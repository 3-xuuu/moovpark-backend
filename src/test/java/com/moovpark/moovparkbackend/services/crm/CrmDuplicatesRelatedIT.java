package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Khách trùng theo SĐT (chuẩn hoá quốc tế) và email, việc liên quan, lọc dòng thời gian theo loại. */
class CrmDuplicatesRelatedIT extends CrmScopeTestSupport {

    @Autowired CrmRelatedService relatedService;
    @Autowired CrmActivityService activityService;

    private Integer create(String email, String phone, String country) {
        return contactService.create(new CreateContact(email, "TT " + uid(), "Lan", phone, null, country, "test")).id();
    }

    @Test
    @DisplayName("0901234567 (VN) khớp +84 901 234 567: cùng một khách bị tìm ra qua SĐT, và phone_hash được ghi")
    void phoneMatchesAcrossFormats() {
        String suffix = String.valueOf(10_000_000 + (int) (Math.random() * 80_000_000));
        String local = "09" + suffix.substring(0, 8);
        Integer id = create("dup-" + uid() + "@example.com", local, "VN");
        assertNotNull(contactRepository.findById(id).orElseThrow().getPhoneHash());

        String international = "+84 " + local.substring(1, 4) + " " + local.substring(4, 7) + " " + local.substring(7);
        var matches = relatedService.duplicates(CrmScope.global(1), null, international, "VN");

        assertTrue(matches.stream().anyMatch(m -> m.contactId().equals(id) && m.matchedOn().contains("PHONE")));
    }

    @Test
    @DisplayName("Email trùng khớp không phân biệt hoa thường; email sai dạng không lỗi, chỉ không có kết quả")
    void emailMatchAndInvalidEmail() {
        String email = "dup-" + uid() + "@example.com";
        Integer id = create(email, null, "VN");

        assertEquals(id, relatedService.duplicates(CrmScope.global(1), email.toUpperCase(), null, null).get(0).contactId());
        assertTrue(relatedService.duplicates(CrmScope.global(1), "khong-phai-email", null, null).isEmpty());
    }

    @Test
    @DisplayName("Tìm trùng chỉ trả khách người hỏi xem được: sales nước khác không dò được khách của nước này")
    void duplicatesRespectScope() {
        User vnRep = user("VN", UserRole.SYSTEM_SALES);
        territory(vnRep, "VN", UserRole.SYSTEM_SALES, false);
        User sgRep = user("SG", UserRole.SYSTEM_SALES);
        territory(sgRep, "SG", UserRole.SYSTEM_SALES, false);
        String email = "dup-" + uid() + "@example.com";
        Integer id = create(email, null, "VN");
        setOwner(id, vnRep.getId());

        assertEquals(1, relatedService.duplicates(guard.scopeOf(vnRep), email, null, null).size());
        assertTrue(relatedService.duplicates(guard.scopeOf(sgRep), email, null, null).isEmpty());
    }

    @Test
    @DisplayName("Việc liên quan: việc mở, ghi chú và thư gần đây; dòng thời gian lọc theo loại chỉ trả loại được chọn")
    void relatedAndTimelineKinds() {
        Integer id = create("rel-" + uid() + "@example.com", null, "VN");
        User me = user("A", UserRole.SYSTEM_SALES);
        activityService.addNote(id, new com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote(
                com.moovpark.moovparkbackend.models.enums.CrmNoteType.NOTE, "ghi chú", null, null), me.getId());
        activityService.createTask(id, new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask("gọi lại",
                java.time.LocalDateTime.now().plusDays(1), me.getId()), me.getId());

        var related = relatedService.related(id);
        assertEquals(1, related.openTasks().size());
        assertEquals(1, related.recentNotes().size());

        var notesOnly = activityService.timeline(id, 0, 50, Set.of("NOTE"));
        assertTrue(notesOnly.items().stream().allMatch(i -> "NOTE".equals(i.kind())));
        assertEquals(1, notesOnly.items().size());
        var tasksOnly = activityService.timeline(id, 0, 50, Set.of("TASK"));
        assertTrue(tasksOnly.items().stream().allMatch(i -> "TASK".equals(i.kind())));
        assertTrue(activityService.timeline(id, 0, 50, null).items().size() >= 2);
    }
}
