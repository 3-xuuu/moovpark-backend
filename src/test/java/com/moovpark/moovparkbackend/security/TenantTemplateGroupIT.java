package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TenantSetting;
import com.moovpark.moovparkbackend.models.TenantTemplateDraft;
import com.moovpark.moovparkbackend.models.enums.ComplexModel;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.TenantSettingRepository;
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Tổ hợp chỉ dùng mẫu tổ hợp, trung tâm chỉ dùng mẫu trung tâm — kiểm ở cả hai đường ghi
 * (cập nhật hồ sơ, lưu nháp), lúc xuất bản và lúc đọc. Site đã lưu mẫu sai nhóm từ trước phải
 * tự về mẫu mặc định của nhóm mà dữ liệu cũ vẫn nằm nguyên trong DB.
 */
class TenantTemplateGroupIT extends RoleAuditTestSupport {

    @Autowired TenantSettingRepository tenantSettingRepository;
    @Autowired ObjectMapper objectMapper;

    /** Trung tâm cần add-on Website mới có trang public; add-on không thuộc phạm vi test này. */
    @SpyBean PublicWebsitePolicy publicWebsitePolicy;

    @BeforeEach
    void websiteIsActive() {
        doReturn(true).when(publicWebsitePolicy).isActive(any());
    }

    private Partner tenant(PartnerType type, ComplexModel model) {
        UserRole role = type == PartnerType.COMPLEX ? UserRole.COMPLEX : UserRole.CENTER;
        return partnerRepository.save(Partner.builder()
                .name("tpl-" + uid())
                .slug("tpl-" + uid())
                .type(type)
                .complexModel(model)
                .userId(user("owner-tpl", role).getId())
                .status(PartnerStatus.ACTIVATE)
                .planName("Enterprise")
                .build());
    }

    private static TenantTemplateDraft draftOf(String key) {
        return new TenantTemplateDraft(key, false, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private TenantSetting savedSetting(Partner p) {
        return tenantSettingRepository.findByPartnerId(p.getId()).orElse(null);
    }

    private void store(Partner p, String liveKey, String draftKey, Map<String, String> copyDraft) {
        TenantSetting s = new TenantSetting();
        s.setPartnerId(p.getId());
        s.setTemplateKey(liveKey);
        if (draftKey != null) s.setTemplateDraft(draftOf(draftKey));
        if (copyDraft != null) s.setLandingCopyDraft(copyDraft);
        if (draftKey != null || copyDraft != null) s.setDraftUpdatedAt(LocalDateTime.now());
        tenantSettingRepository.save(s);
    }

    private JsonNode json(MvcResult r) throws Exception {
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(200);
        return objectMapper.readTree(r.getResponse().getContentAsByteArray());
    }

    @ParameterizedTest(name = "{0} chọn {1} -> cho phép: {2}")
    @CsvSource({
            "COMPLEX,STANDARD,true", "COMPLEX,RESORT,true", "COMPLEX,FLAGSHIP,true",
            "COMPLEX,CENTER,false", "COMPLEX,PLAYFUL,false",
            "CENTER,STANDARD,false", "CENTER,RESORT,false", "CENTER,FLAGSHIP,false",
            "CENTER,CENTER,true", "CENTER,PLAYFUL,true"})
    void bothWritePathsOnlyAcceptTheAccountsOwnGroup(PartnerType type, String key, boolean allowed) throws Exception {
        Partner viaDraft = tenant(type, null);
        int draftStatus = mockMvc.perform(patch("/api/partner/tenant-info/draft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"template\":{\"templateKey\":\"" + key + "\",\"applyDefaults\":false}}")
                        .header("Authorization", bearer(ownerUserOf(viaDraft))))
                .andReturn().getResponse().getStatus();
        assertThat(draftStatus).isEqualTo(allowed ? 200 : 400);

        Partner viaProfile = tenant(type, null);
        int profileStatus = mockMvc.perform(multipart(HttpMethod.PATCH, "/api/partners/" + viaProfile.getId())
                        .file(new MockMultipartFile("data", "", "application/json",
                                ("{\"templateKey\":\"" + key + "\"}").getBytes()))
                        .header("Authorization", bearer(ownerUserOf(viaProfile))))
                .andReturn().getResponse().getStatus();
        assertThat(profileStatus).isEqualTo(allowed ? 200 : 400);
        TenantSetting saved = savedSetting(viaProfile);
        assertThat(saved != null ? saved.getTemplateKey() : null).isEqualTo(allowed ? key : null);
    }

    @ParameterizedTest(name = "{0} (mô hình {1}) đang lưu {2} -> hiển thị {3}")
    @CsvSource({
            "COMPLEX,RESORT,CENTER,RESORT", "COMPLEX,FLAGSHIP,PLAYFUL,FLAGSHIP", "COMPLEX,RESORT,STANDARD,STANDARD",
            "CENTER,,FLAGSHIP,CENTER", "CENTER,,PLAYFUL,PLAYFUL"})
    void readFallsBackToTheGroupDefaultWithoutTouchingStoredData(
            PartnerType type, ComplexModel model, String stored, String shown) throws Exception {
        Partner p = tenant(type, model);
        store(p, stored, null, null);

        JsonNode publicPage = json(mockMvc.perform(get("/api/public/tenants/" + p.getSlug())).andReturn());
        JsonNode admin = json(mockMvc.perform(get("/api/partner/tenant-info")
                .header("Authorization", bearer(ownerUserOf(p)))).andReturn());

        assertThat(publicPage.path("complexModel").asText()).isEqualTo(shown);
        assertThat(admin.path("complexModel").asText()).isEqualTo(shown);
        assertThat(savedSetting(p).getTemplateKey()).isEqualTo(stored);
    }

    @Test
    @DisplayName("Nháp cũ mang mẫu sai nhóm: xem trước không dùng, xuất bản bỏ mẫu nhưng vẫn xuất bản phần chữ")
    void publishingAnOldDraftDropsOnlyTheForeignTemplate() throws Exception {
        Partner p = tenant(PartnerType.CENTER, null);
        store(p, "PLAYFUL", "FLAGSHIP", Map.of("hero.title", "Chào phụ huynh"));
        String auth = bearer(ownerUserOf(p));

        JsonNode preview = json(mockMvc.perform(get("/api/partner/tenant-info/preview")
                .param("slug", p.getSlug()).header("Authorization", auth)).andReturn());
        assertThat(preview.path("tenant").path("complexModel").asText()).isEqualTo("PLAYFUL");

        JsonNode before = json(mockMvc.perform(get("/api/partner/tenant-info")
                .header("Authorization", auth)).andReturn());
        assertThat(before.path("draft").path("template").isObject()).isFalse();

        JsonNode after = json(mockMvc.perform(post("/api/partner/tenant-info/draft/publish")
                .header("Authorization", auth)).andReturn());
        assertThat(after.path("complexModel").asText()).isEqualTo("PLAYFUL");

        TenantSetting saved = savedSetting(p);
        assertThat(saved.getTemplateKey()).isEqualTo("PLAYFUL");
        assertThat(saved.getTemplateDraft()).isNull();
        assertThat(saved.getLandingCopy()).containsEntry("hero.title", "Chào phụ huynh");
    }
}
