package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.FranchisePage;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.CourseData;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.GalleryImage;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TenantMap;
import com.moovpark.moovparkbackend.models.TenantMapPin;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.impl.DatabaseTenantTranslationCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatabaseTenantTranslationCatalogTest {
    @Mock PartnerRepository partners;
    @Mock TenantSettingRepository settings;
    @Mock EventRepository events;
    @Mock AcademicProgramRepository programs;
    @Mock CourseRepository courses;
    @Mock CourseDataRepository courseData;
    @Mock LessonRepository lessons;
    @Mock FaqRepository faqs;
    @Mock BlogPostRepository blogs;
    @Mock AboutPageRepository aboutPages;
    @Mock FranchisePageRepository franchisePages;
    @Mock TestimonialRepository testimonials;
    @Mock SafetyPillarRepository safety;
    @Mock GalleryImageRepository gallery;
    @Mock StatRepository stats;
    @Mock AiSuggestedQuestionRepository questions;
    @Mock CenterKeyConfigRepository keyConfigs;
    @Mock TeacherRepository teachers;
    @Mock TenantMapRepository tenantMaps;
    @Mock com.moovpark.moovparkbackend.repositories.PointProgramRepository pointPrograms;
    @Mock com.moovpark.moovparkbackend.repositories.PointTopupPackageRepository pointPackages;
    @Mock com.moovpark.moovparkbackend.repositories.PointCatalogItemRepository pointItems;
    @Mock com.moovpark.moovparkbackend.repositories.PointTopupCampaignRepository pointCampaigns;

    @InjectMocks DatabaseTenantTranslationCatalog catalog;

    @Test
    void scansChildContentAndFranchiseVideoCopy() {
        Partner root = Partner.builder().id(1).sourceLang("vi").build();
        Partner child = Partner.builder().id(2).parentId(1).sourceLang("vi").introduction("Chi nhanh").build();
        when(partners.findById(1)).thenReturn(Optional.of(root));
        when(partners.findById(2)).thenReturn(Optional.of(child));
        when(partners.findByParentId(1)).thenReturn(List.of(child));
        when(partners.findByParentId(2)).thenReturn(List.of());

        FranchisePage page = FranchisePage.builder()
                .id(9).partnerId(1).videoHeading("Cau chuyen")
                .videoBody("Xem hanh trinh cua chung toi").build();
        when(franchisePages.findByPartnerId(1)).thenReturn(Optional.of(page));

        List<TranslatableContentSavedEvent> fields = catalog.scan(1);

        assertThat(fields).extracting(TranslatableContentSavedEvent::entityType,
                        TranslatableContentSavedEvent::entityId,
                        TranslatableContentSavedEvent::fieldName)
                .contains(
                        org.assertj.core.groups.Tuple.tuple("franchise_section", 9, "video.heading"),
                        org.assertj.core.groups.Tuple.tuple("franchise_section", 9, "video.body"),
                        org.assertj.core.groups.Tuple.tuple("partner", 2, "introduction"));
    }

    @Test
    void scansEveryDynamicPublicField() {
        Partner root = Partner.builder().id(1).sourceLang("vi").build();
        when(partners.findById(1)).thenReturn(Optional.of(root));
        when(partners.findByParentId(1)).thenReturn(List.of());
        when(events.findByPartnerIdOrderByCreatedAtDesc(1)).thenReturn(List.of(
                Event.builder().id(2).partnerId(1).title("Sự kiện").tag("Trại hè").location("Sảnh chính").build()));
        when(courses.findByPartnerIdIn(List.of(1))).thenReturn(List.of(
                Course.builder().id(3).partnerId(1).programId(9).title("Robotics").level("Cơ bản").build()));
        when(courseData.findByPartnerId(1)).thenReturn(List.of(
                CourseData.builder().id(4).partnerId(1).courseId(3)
                        .extraFields(Map.of("Độ tuổi", List.of("6–8 tuổi"))).build()));
        when(teachers.findByRootTenantId(1)).thenReturn(List.of(
                Teacher.builder().id(5).rootTenantId(1).degree("Thạc sĩ")
                        .areaOfExpertise("STEM").yearsOfExperience("6 năm").build()));
        when(gallery.findByPartnerIdOrderByDisplayOrderAsc(1)).thenReturn(List.of(
                GalleryImage.builder().id(6).partnerId(1).url("image.jpg").alt("Phòng học").build()));
        TenantMapPin pin = TenantMapPin.builder().id(7).customLabel("Phòng lab").build();
        when(tenantMaps.findByPartnerId(1)).thenReturn(Optional.of(
                TenantMap.builder().id(8).partnerId(1).pins(List.of(pin)).build()));

        List<TranslatableContentSavedEvent> fields = catalog.scan(1);

        assertThat(fields).extracting(TranslatableContentSavedEvent::entityType,
                        TranslatableContentSavedEvent::entityId,
                        TranslatableContentSavedEvent::fieldName)
                .contains(
                        org.assertj.core.groups.Tuple.tuple("event", 2, "tag"),
                        org.assertj.core.groups.Tuple.tuple("event", 2, "location"),
                        org.assertj.core.groups.Tuple.tuple("course", 3, "level"),
                        org.assertj.core.groups.Tuple.tuple("teacher", 5, "degree"),
                        org.assertj.core.groups.Tuple.tuple("teacher", 5, "areaOfExpertise"),
                        org.assertj.core.groups.Tuple.tuple("teacher", 5, "yearsOfExperience"),
                        org.assertj.core.groups.Tuple.tuple("galleryImage", 6, "alt"),
                        org.assertj.core.groups.Tuple.tuple("tenant_map_pin", 7, "customLabel"));
        assertThat(fields).anySatisfy(field -> {
            assertThat(field.entityType()).isEqualTo("course_data");
            assertThat(field.sourceText()).isIn("Độ tuổi", "6–8 tuổi");
        });
    }
}
