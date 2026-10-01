package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillPoint;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillSeries;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentGrowthProfile;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentRoadmapStep;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.SuggestedCourse;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GrowthProfilePdfServiceTest {

    @Test
    void rendersUnicodeBrandingDeterministicProgressAndChildSafetyNotice() throws Exception {
        ReportTemplateRepository templates = mock(ReportTemplateRepository.class);
        PartnerRepository partners = mock(PartnerRepository.class);
        Partner root = Partner.builder().id(10).name("Trung tâm Ánh Dương").build();
        ReportTemplate template = ReportTemplate.builder().id(20).rootTenantId(10).status("PUBLISHED")
                .headerText("Hành trình trưởng thành").footerText("Đồng hành cùng gia đình")
                .primaryColor("#0f766e").orientation("PORTRAIT").pageSize("A4").build();
        when(partners.findById(10)).thenReturn(Optional.of(root));
        when(templates.findInScopeByStatus(10, null, "PUBLISHED")).thenReturn(List.of(template));

        var service = new GrowthProfilePdfServiceImpl(new PdfRenderSupport(), templates, partners);
        ParentGrowthProfile profile = new ParentGrowthProfile(30, 40, "Bé Nguyễn Minh", root.getName(), "vi",
                "Con chủ động thử nhiều cách phù hợp với hoạt động.",
                List.of(new SkillInsight("Tư duy logic", "UP", "Con vận dụng chiến lược quen thuộc linh hoạt hơn.")),
                List.of("Học tốt qua ví dụ trực quan và thực hành."),
                List.of(new ParentRoadmapStep("1-3m", "Củng cố thói quen học tập.",
                        List.of("Thực hành theo từng bước."), List.of("Kể lại hoạt động trong ngày."),
                        new SuggestedCourse(50, "Robotics Khám phá", "Level 2", false))),
                List.of("Ghi nhận nỗ lực và đặt câu hỏi mở."),
                List.of(new SkillSeries("logic", "Tư duy logic", "UP",
                        List.of(new SkillPoint(LocalDate.of(2026, 9, 20), 78.5, 2)))),
                LocalDateTime.of(2026, 10, 1, 9, 0), LocalDateTime.of(2026, 9, 30, 9, 0));

        byte[] bytes = service.render(profile, 10, null);
        assertThat(bytes).startsWith((byte) '%', (byte) 'P', (byte) 'D', (byte) 'F');
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(bytes))) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Hành trình trưởng thành", "Hồ sơ phát triển học viên",
                    "Bé Nguyễn Minh", "Tư duy logic", "78.5 / 100", "Robotics Khám phá",
                    "không phải đánh giá hay chẩn đoán y khoa/tâm lý", "Đồng hành cùng gia đình");
            assertThat(text).doesNotContain("#");
        }
    }
}
