package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiTrialBookingRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiPlacementBookingRequest;
import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import com.moovpark.moovparkbackend.repositories.PlacementTestRepository;
import com.moovpark.moovparkbackend.services.AiContextService;
import com.moovpark.moovparkbackend.services.TrialService;
import com.moovpark.moovparkbackend.services.PlacementTestService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L3: Moov AI đọc các buổi còn nhận học thử và đặt chỗ cho phụ huynh (tool get_trial_slots /
 * book_trial). Gọi thẳng service: cổng service-key của controller fail-closed khi test không cấu hình khoá.
 */
class AiTrialIT extends RoleAuditTestSupport {

    @Autowired AiContextService aiContext;
    @Autowired TrialService trialService;
    @Autowired LeadRepository leadRepository;
    @Autowired TrialBookingRepository trialBookingRepository;
    @Autowired PlacementTestRepository placementTestRepository;
    @Autowired PlacementTestService placementTestService;

    private Partner publicRoot() {
        Partner root = rootCenter("AIT" + uid());
        root.setSlug("ait" + uid().toLowerCase());
        return partnerRepository.save(root);
    }

    private ClassEntity classOf(Partner node, int capacity, boolean allowTrial) {
        ClassEntity c = classOf(node);
        c.setCapacity(capacity);
        c.setAllowTrial(allowTrial);
        return classRepository.save(c);
    }

    private ClassSchedule sessionIn(ClassEntity clazz, Partner node, LocalDateTime start) {
        User teacher = teacherOf(node);
        ClassSchedule cs = scheduleOf(clazz, teacherIdOf(teacher), node.getId());
        cs.setDate(start.toLocalDate());
        cs.setStartTime(start.toLocalTime().withNano(0));
        cs.setEndTime(start.toLocalTime().withNano(0).plusHours(1));
        return classScheduleRepository.save(cs);
    }

    private AiTrialBookingRequest booking(Partner node, String chatId, ClassSchedule schedule, String phone) {
        return new AiTrialBookingRequest(node.getId(), chatId, null, schedule.getId(), "Mai", phone, null, 6, null, null);
    }

    @Test
    @DisplayName("L3 AI: lát cắt trial-slots chỉ có buổi của lớp bật học thử, còn chỗ, của đúng trung tâm; không lộ tên học viên hay giáo viên")
    void slotsSlice() {
        Partner root = publicRoot();
        Partner other = publicRoot();
        ClassEntity open = classOf(root, 10, true);
        ClassEntity closed = classOf(root, 10, false);
        ClassEntity full = classOf(root, 1, true);
        enrollStudent(studentOf(root, null), full);
        ClassSchedule offered = sessionIn(open, root, LocalDateTime.now().plusDays(3));
        ClassSchedule notTrial = sessionIn(closed, root, LocalDateTime.now().plusDays(3));
        ClassSchedule fullSlot = sessionIn(full, root, LocalDateTime.now().plusDays(3));
        ClassSchedule foreign = sessionIn(classOf(other, 10, true), other, LocalDateTime.now().plusDays(3));

        var slice = aiContext.getTrialSlots(root.getId(), "vi");
        var ids = slice.data().stream().map(AiContextResponse.TrialSlotItem::scheduleId).toList();
        assertThat(ids).contains(offered.getId()).doesNotContain(notTrial.getId(), fullSlot.getId(), foreign.getId());
        var item = slice.data().stream().filter(i -> i.scheduleId().equals(offered.getId())).findFirst().orElseThrow();
        assertThat(item.className()).isEqualTo(open.getClassName());
        assertThat(item.branchName()).isEqualTo(root.getName());
        assertThat(item.seatsLeft()).isEqualTo(10);
        assertThat(AiContextResponse.TrialSlotItem.class.getRecordComponents())
                .extracting(c -> c.getName()).doesNotContain("teacherName", "studentName", "teacherId");
    }

    @Test
    @DisplayName("L3 AI: chat của chi nhánh chỉ thấy và chỉ đặt được lớp của chi nhánh đó")
    void branchChatSeesOnlyItsOwnClasses() {
        Partner root = publicRoot();
        Partner branch = branchOf(root, "ait" + uid());
        branch.setSlug("aitb" + uid().toLowerCase());
        partnerRepository.save(branch);
        ClassSchedule atRoot = sessionIn(classOf(root, 10, true), root, LocalDateTime.now().plusDays(2));
        ClassSchedule atBranch = sessionIn(classOf(branch, 10, true), branch, LocalDateTime.now().plusDays(2));

        var ids = aiContext.getTrialSlots(branch.getId(), "vi").data().stream()
                .map(AiContextResponse.TrialSlotItem::scheduleId).toList();
        assertThat(ids).contains(atBranch.getId()).doesNotContain(atRoot.getId());
        assertThat(aiContext.getTrialSlots(root.getId(), "vi").data().stream()
                .map(AiContextResponse.TrialSlotItem::scheduleId).toList()).contains(atRoot.getId(), atBranch.getId());

        assertThatThrownBy(() -> trialService.bookFromAi(booking(branch, "chat-" + uid(), atRoot, "0911000001")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(trialService.bookFromAi(booking(branch, "chat-" + uid(), atBranch, "0911000002")).bookingId()).isNotNull();
    }

    @Test
    @DisplayName("L3 AI: book_trial tạo lead AI_CHAT ở HỌC THỬ + lượt đặt; chat đó đặt lần hai bị chặn (mỗi lead một lượt)")
    void bookCreatesTheLeadAndTheBooking() {
        Partner root = publicRoot();
        ClassSchedule slot = sessionIn(classOf(root, 10, true), root, LocalDateTime.now().plusDays(2));
        ClassSchedule second = sessionIn(classOf(root, 10, true), root, LocalDateTime.now().plusDays(3));
        String chat = "chat-" + uid();

        var result = trialService.bookFromAi(booking(root, chat, slot, "0912000001"));
        Lead lead = leadRepository.findById(result.leadId()).orElseThrow();
        assertThat(lead.getSource()).isEqualTo(LeadSource.AI_CHAT);
        assertThat(lead.getStage()).isEqualTo(LeadStage.TRIAL);
        assertThat(lead.getParentName()).isEqualTo("Mai");
        assertThat(lead.getNote()).contains("Chat: " + chat);
        assertThat(result.date()).isEqualTo(slot.getDate());
        assertThat(trialBookingRepository.findById(result.bookingId()).orElseThrow().getLeadId()).isEqualTo(lead.getId());

        // Cùng chat + cùng SĐT: vẫn là lead đó, nhưng lượt học thử miễn phí đã dùng.
        assertThatThrownBy(() -> trialService.bookFromAi(booking(root, chat, second, "0912000001")))
                .isInstanceOf(BusinessException.class);
        assertThat(leadRepository.findAll().stream().filter(l -> l.getNote() != null && l.getNote().contains("Chat: " + chat)).count())
                .as("không nhân đôi lead").isEqualTo(1);
    }

    @Test
    @DisplayName("L3 AI: đặt chỗ lỗi (buổi đầy) thì không để lại lead mồ côi do lượt này tạo; buổi của trung tâm khác → không tìm thấy")
    void failedBookingLeavesNoOrphanLead() {
        Partner root = publicRoot();
        Partner other = publicRoot();
        ClassEntity tiny = classOf(root, 1, true);
        enrollStudent(studentOf(root, null), tiny);
        ClassSchedule fullSlot = sessionIn(tiny, root, LocalDateTime.now().plusDays(2));
        ClassSchedule foreign = sessionIn(classOf(other, 10, true), other, LocalDateTime.now().plusDays(2));
        long before = leadRepository.count();

        assertThatThrownBy(() -> trialService.bookFromAi(booking(root, "chat-" + uid(), fullSlot, "0913000001")))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> trialService.bookFromAi(booking(root, "chat-" + uid(), foreign, "0913000002")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(leadRepository.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("L3 AI: đặt kiểm tra đầu vào tạo lead và lịch trong cùng transaction")
    void schedulesPlacementTest() {
        Partner root = publicRoot();
        String chat = "placement-" + uid();
        LocalDateTime when = LocalDateTime.now().plusDays(4).withSecond(0).withNano(0);
        var result = placementTestService.scheduleFromAi(new AiPlacementBookingRequest(root.getId(), chat, null,
                when, null, "Mai", "0914000001", null, 8, "English", "Needs a level test"));

        Lead lead = leadRepository.findById(result.leadId()).orElseThrow();
        assertThat(lead.getSource()).isEqualTo(LeadSource.AI_CHAT);
        assertThat(lead.getStage()).isEqualTo(LeadStage.CONSULTED);
        assertThat(result.scheduledAt()).isEqualTo(when);
        assertThat(placementTestRepository.findById(result.placementTestId()).orElseThrow().getLeadId()).isEqualTo(lead.getId());
    }
}
