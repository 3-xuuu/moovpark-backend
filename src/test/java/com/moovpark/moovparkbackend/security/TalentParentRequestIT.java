package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TalentParentRequestIT extends RoleAuditTestSupport {
    @Autowired TalentParentRequestRepository requests;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Autowired JobPostRepository jobs;
    @MockBean FlexibleAddonService addons;
    @MockBean com.moovpark.moovparkbackend.services.security.BotVerificationService bots;
    @org.springframework.boot.test.mock.mockito.SpyBean com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter limiter;
    /** Mặc định mọi trung tâm còn add-on Talent; test B12 tự tắt cho trung tâm cần ẩn. */
    private final java.util.Set<Integer> lapsed = new java.util.HashSet<>();
    @BeforeEach void everyCenterIsEntitled() {
        org.mockito.Mockito.when(addons.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).thenAnswer(inv ->
            partnerRepository.findAll().stream().map(Partner::getId).filter(id -> !lapsed.contains(id))
                .collect(java.util.stream.Collectors.toSet()));
        org.mockito.Mockito.when(addons.hasEntitlement(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.eq(FlexibleAddonCode.TALENT_NETWORK)))
            .thenAnswer(inv -> !lapsed.contains(inv.<Integer>getArgument(0)));
    }
    private Partner center() {
        var p = rootCenter("Talent-center"); p.setSlug("talent-center-" + uid());
        p.setIntroduction("Public introduction"); return partnerRepository.save(p);
    }
    private String body(boolean consent) {
        return """
            {"parentName":"Parent private", "parentPhone":"0901234567", "parentEmail":"parent@test.local",
            "subject":"Math", "gradeLevel":"Grade 5", "schedule":"Monday evenings",
            "location":"District 1", "budget":"200000 VND/session", "note":"Private requirements", "consent":%s}
            """.formatted(consent);
    }
    @Test void publicDirectoryFiltersInactiveAndNeverExposesParentData() throws Exception {
        var active = center(); var inactive = center(); inactive.setStatus(PartnerStatus.SUSPENDED); partnerRepository.save(inactive);
        for (int variant = 0; variant < 4; variant++) {
            var hidden = center(); hidden.setName(active.getName()+" hidden "+variant);
            if (variant == 0) hidden.setType(PartnerType.COMPLEX);
            if (variant == 1) hidden.setSlug("");
            if (variant == 2) hidden.setSlug(null);
            if (variant == 3) hidden.setParentId(active.getId());
            partnerRepository.save(hidden);
        }
        inactive.setName(active.getName()+" suspended"); partnerRepository.save(inactive);
        mockMvc.perform(get("/api/public/talent/centers").param("q", active.getName()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].slug").value(active.getSlug()))
            .andExpect(jsonPath("$.content[0].userId").doesNotExist())
            .andExpect(jsonPath("$.content[0].phone").doesNotExist())
            .andExpect(jsonPath("$.content[0].verified").value(false)).andExpect(jsonPath("$.content[0].moovOs").value(true))
            .andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.size").value(20));
        mockMvc.perform(get("/api/public/talent/centers/"+inactive.getSlug())).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/public/talent/centers/"+inactive.getSlug()+"/requests")
            .contentType("application/json").content(body(true))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/talent/centers").param("page","-1")).andExpect(status().isBadRequest());
    }
    @Test void requestRequiresConsentAndCreatesPrivatePendingRecord() throws Exception {
        var p = center(); String url = "/api/public/talent/centers/"+p.getSlug()+"/requests";
        mockMvc.perform(post(url).contentType("application/json").content(body(false))).andExpect(status().isBadRequest());
        assertThat(requests.findByPartnerIdOrderByCreatedAtDesc(p.getId(),org.springframework.data.domain.PageRequest.of(0,20))).isEmpty();
        mockMvc.perform(post(url).contentType("application/json").content(body(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        var r = requests.findByPartnerIdOrderByCreatedAtDesc(p.getId(),org.springframework.data.domain.PageRequest.of(0,20)).getContent().getFirst();
        assertThat(r.getParentName()).isEqualTo("Parent private"); assertThat(r.getSubject()).isEqualTo("Math");
        assertThat(r.getStatus()).isEqualTo("PENDING"); assertThat(r.getJobPostId()).isNull(); assertThat(r.getConsentedAt()).isNotNull();
        mockMvc.perform(get("/api/public/talent/centers/"+p.getSlug())).andExpect(status().isOk())
            .andExpect(jsonPath("$.parentName").doesNotExist()).andExpect(jsonPath("$.phone").doesNotExist());
        // Chưa chấp nhận: trung tâm nhận yêu cầu chỉ thấy số đã che, không có email.
        mockMvc.perform(get("/api/partner/job-posts/parent-requests").header("Authorization",bearer(ownerUserOf(p))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].parentPhone").value("0901 ••• 567"))
            .andExpect(jsonPath("$.content[0].parentEmail").isEmpty());
        mockMvc.perform(get("/api/partner/job-posts/parent-requests")).andExpect(status().isUnauthorized());
        var other = center();
        mockMvc.perform(get("/api/partner/job-posts/parent-requests").header("Authorization",bearer(ownerUserOf(other))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
        mockMvc.perform(post("/api/partner/job-posts/parent-requests/"+r.getId()+"/reject")
            .header("Authorization",bearer(ownerUserOf(other)))).andExpect(status().isNotFound());
    }
    @Test void botRejectionDoesNotPersistParentData() throws Exception {
        var p = center();
        org.mockito.Mockito.doThrow(new com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException())
            .when(bots).verify(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("talent_parent_request"),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        mockMvc.perform(post("/api/public/talent/centers/"+p.getSlug()+"/requests")
            .contentType("application/json").content(body(true))).andExpect(status().isBadRequest());
        assertThat(requests.findByPartnerIdOrderByCreatedAtDesc(p.getId(),org.springframework.data.domain.PageRequest.of(0,20))).isEmpty();
    }
    @Test void rateLimitRejectsBeforeBotVerificationAndPersistence() throws Exception {
        var p = center();
        org.mockito.Mockito.doReturn(false).when(limiter).tryAcquireForm(org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.eq("talent-parent:"+p.getSlug()));
        mockMvc.perform(post("/api/public/talent/centers/"+p.getSlug()+"/requests")
            .contentType("application/json").content(body(true))).andExpect(status().isTooManyRequests());
        org.mockito.Mockito.verifyNoInteractions(bots);
        assertThat(requests.findByPartnerIdOrderByCreatedAtDesc(p.getId(),org.springframework.data.domain.PageRequest.of(0,20))).isEmpty();
    }
    @Test void ownerAcceptsOnceIntoDraftAndCanRejectOwnRequest() throws Exception {
        var p = center();
        mockMvc.perform(post("/api/public/talent/centers/"+p.getSlug()+"/requests").contentType("application/json").content(body(true)))
            .andExpect(status().isOk());
        var r = requests.findByPartnerIdOrderByCreatedAtDesc(p.getId(),org.springframework.data.domain.PageRequest.of(0,20)).getContent().getFirst();
        var category = jobCategoryRepository.save(JobCategory.builder().groupCode("TEACHING").code("pr-"+uid())
            .slug("pr-"+uid()).name("Tutor").track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
        String payload = "{\"jobCategoryId\":"+category.getId()+",\"title\":\"Tutor Math\",\"employmentType\":\"PART_TIME\",\"country\":\"VN\"}";
        String url = "/api/partner/job-posts/parent-requests/"+r.getId()+"/accept";
        var other = center();
        long before = jobs.count();
        mockMvc.perform(post(url).header("Authorization",bearer(ownerUserOf(other))).contentType("application/json").content(payload))
            .andExpect(status().isNotFound());
        assertThat(jobs.count()).isEqualTo(before);
        assertThat(requests.findById(r.getId()).orElseThrow().getStatus()).isEqualTo("PENDING");
        var response = mockMvc.perform(post(url).header("Authorization",bearer(ownerUserOf(p))).contentType("application/json").content(payload))
            .andExpect(status().isOk()).andReturn();
        int id = objectMapper.readTree(response.getResponse().getContentAsString()).get("id").asInt();
        var job = jobs.findById(id).orElseThrow();
        assertThat(job.getStatus()).isEqualTo(JobPostStatus.DRAFT); assertThat(job.getPartnerId()).isEqualTo(p.getId());
        assertThat(job.getContactName()).isNull(); assertThat(job.getContactPhone()).isNull();
        assertThat(requests.findById(r.getId()).orElseThrow().getJobPostId()).isEqualTo(id);
        assertThat(requests.findById(r.getId()).orElseThrow().getStatus()).isEqualTo("ACCEPTED");
        mockMvc.perform(get("/api/partner/job-posts/parent-requests").header("Authorization",bearer(ownerUserOf(p))))
            .andExpect(jsonPath("$.content[0].parentPhone").value("0901234567"))
            .andExpect(jsonPath("$.content[0].parentEmail").value("parent@test.local"));
        mockMvc.perform(post(url).header("Authorization",bearer(ownerUserOf(p))).contentType("application/json").content(payload))
            .andExpect(status().isBadRequest());
        var rejected = requests.save(TalentParentRequest.builder().partnerId(p.getId()).parentName("Parent")
            .parentPhone("0901234567").subject("Math").gradeLevel("5").schedule("Mon").location("City").budget("200k")
            .consentedAt(java.time.LocalDateTime.now()).build());
        mockMvc.perform(post("/api/partner/job-posts/parent-requests/"+rejected.getId()+"/reject").header("Authorization",bearer(ownerUserOf(p))))
            .andExpect(status().isOk());
        assertThat(requests.findById(rejected.getId()).orElseThrow().getStatus()).isEqualTo("REJECTED");
    }
    @Test void centersWithoutTheTalentAddonAreHiddenAndCannotReceiveRequests() throws Exception {
        var active = center(); var noAddon = center(); noAddon.setName(active.getName()+" no-addon"); partnerRepository.save(noAddon);
        lapsed.add(noAddon.getId());
        mockMvc.perform(get("/api/public/talent/centers").param("q", active.getName()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].slug").value(active.getSlug()));
        mockMvc.perform(get("/api/public/talent/centers/"+noAddon.getSlug())).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/public/talent/centers/"+noAddon.getSlug()+"/requests")
            .contentType("application/json").content(body(true))).andExpect(status().isNotFound());
        assertThat(requests.findByPartnerIdOrderByCreatedAtDesc(noAddon.getId(),org.springframework.data.domain.PageRequest.of(0,20))).isEmpty();
    }
    @Test void centerIsEmailedWithoutParentContactWhenARequestArrives() throws Exception {
        var p = center(); p.setEmail("hr-"+uid()+"@center.test"); partnerRepository.save(p);
        mockMvc.perform(post("/api/public/talent/centers/"+p.getSlug()+"/requests").contentType("application/json").content(body(true)))
            .andExpect(status().isOk());
        var html = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(emailService, org.mockito.Mockito.timeout(5000))
            .sendEmail(org.mockito.ArgumentMatchers.eq(p.getEmail()), org.mockito.ArgumentMatchers.contains("Math"), html.capture());
        assertThat(html.getValue()).contains("District 1").doesNotContain("0901234567").doesNotContain("parent@test.local");
    }
    @Test void partnerListReturnsDtoFields() throws Exception {
        var p = center();
        mockMvc.perform(post("/api/public/talent/centers/"+p.getSlug()+"/requests").contentType("application/json").content(body(true)))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/partner/job-posts/parent-requests").header("Authorization",bearer(ownerUserOf(p))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].parentName").value("Parent private"))
            .andExpect(jsonPath("$.content[0].status").value("PENDING"))
            .andExpect(jsonPath("$.content[0].createdAt").exists())
            .andExpect(jsonPath("$.content[0].partnerId").doesNotExist())
            .andExpect(jsonPath("$.content[0].consentedAt").doesNotExist());
    }
}
