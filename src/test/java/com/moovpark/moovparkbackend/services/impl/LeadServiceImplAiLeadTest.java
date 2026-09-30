package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadResponse;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.LeadParentProfileService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.StudentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** submitFromAi: leadId từ ai-service chỉ được dùng khi lead thuộc đúng chat gửi lên (review AI 2026-09-25). */
@ExtendWith(MockitoExtension.class)
class LeadServiceImplAiLeadTest {

    @Mock LeadRepository leadRepository;
    @Mock LeadStageEventRepository stageEventRepository;
    @Mock LeadActivityRepository activityRepository;
    @Mock StaffRepository staffRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock ParentRepository parentRepository;
    @Mock CallerContextService callerContextService;
    @Mock StudentService studentService;
    @Mock LeadParentProfileService parentProfileService;
    @Mock NotificationService notificationService;
    @Mock RegistrationService registrationService;
    @Mock StudentRepository studentRepository;
    @Mock RegistrationRequestRepository registrationRequestRepository;
    @Mock UserRepository userRepository;

    // P4.3: luật "trụ sở chỉ xem lead của đơn vị đối tác" được kiểm ở P43PartnerRunReadOnlyIT.
    @Mock com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;

    @InjectMocks LeadServiceImpl leadService;

    private static final int NODE = 12;

    private Lead aiLead(int id, String chatId) {
        return Lead.builder()
                .id(id)
                .partnerId(NODE)
                .sourcePartnerId(NODE)
                .assignedPartnerId(NODE)
                .parentName("Chị Lan")
                .parentPhone("0912000111")
                .source(LeadSource.AI_CHAT)
                .note("[AI · WARM] Need: soccer\nChat: " + chatId)
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();
    }

    private AiLeadRequest request(Integer leadId, String chatId) {
        return new AiLeadRequest(NODE, chatId, leadId, "Anh Minh", "0987000222", null,
                null, List.of(), null, null, null, "Need: robotics", "HOT");
    }

    private void stubPartner() {
        Partner partner = new Partner();
        partner.setId(NODE);
        when(partnerRepository.findById(NODE)).thenReturn(Optional.of(partner));
        lenient().when(leadRepository.save(any(Lead.class))).thenAnswer(inv -> {
            Lead l = inv.getArgument(0);
            if (l.getId() == null) l.setId(999);
            return l;
        });
    }

    @Test
    void leadIdOfAnotherChatIsIgnored() {
        stubPartner();
        Lead victim = aiLead(1234, "chat-other");
        when(leadRepository.findById(1234)).thenReturn(Optional.of(victim));
        when(leadRepository.findSiblingLeadsAtNode(eq(NODE), anyInt(), any(), any())).thenReturn(List.of());

        AiLeadResponse out = leadService.submitFromAi(request(1234, "chat-mine"));

        assertFalse(out.updated(), "không được cập nhật lead của chat khác");
        assertEquals(999, out.leadId());
        assertEquals("Chị Lan", victim.getParentName());
        assertFalse(victim.getNote().contains("robotics"));
    }

    @Test
    void leadIdOfSameChatIsUpdated() {
        stubPartner();
        Lead own = aiLead(55, "chat-mine");
        when(leadRepository.findById(55)).thenReturn(Optional.of(own));

        AiLeadResponse out = leadService.submitFromAi(request(55, "chat-mine"));

        assertTrue(out.updated());
        assertEquals(55, out.leadId());
        assertTrue(own.getNote().contains("robotics"));
    }

    @Test
    void chatIdPrefixDoesNotMatch() {
        stubPartner();
        Lead other = aiLead(77, "chat-mine-2");
        when(leadRepository.findById(77)).thenReturn(Optional.of(other));
        when(leadRepository.findSiblingLeadsAtNode(eq(NODE), anyInt(), any(), any())).thenReturn(List.of());

        AiLeadResponse out = leadService.submitFromAi(request(77, "chat-mine"));

        assertFalse(out.updated());
    }
}
