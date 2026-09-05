package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AcademyAdminServiceStorageQuotaTest {

    @Test
    void systemAdminUploadForTenantCourseUsesThatTenantsQuota() {
        AcademyCourseRepository courseRepository = mock(AcademyCourseRepository.class);
        AcademyModuleRepository moduleRepository = mock(AcademyModuleRepository.class);
        AcademyLessonRepository lessonRepository = mock(AcademyLessonRepository.class);
        AttachmentRepository attachmentRepository = mock(AttachmentRepository.class);
        FileService fileService = mock(FileService.class);
        PlanQuotaValidator quotaValidator = mock(PlanQuotaValidator.class);

        AcademyAdminServiceImpl service = new AcademyAdminServiceImpl(
                courseRepository, moduleRepository, lessonRepository, attachmentRepository,
                fileService, mock(ApplicationEventPublisher.class), quotaValidator);

        AcademyCourse tenantCourse = AcademyCourse.builder().id(100).partnerId(42).build();
        AcademyModule module = AcademyModule.builder().id(10).courseId(100).build();
        AcademyLesson lesson = AcademyLesson.builder()
                .id(1).moduleId(10).title("Video").attachmentId(20).build();
        Attachment oldAttachment = Attachment.builder()
                .id(20).attachableType(AttachableType.ACADEMY_LESSON).attachableId(1)
                .fileUrl("old.mp4").fileSize(100L).build();
        Attachment savedAttachment = Attachment.builder()
                .id(21).attachableType(AttachableType.ACADEMY_LESSON).attachableId(1)
                .fileUrl("new.mp4").fileSize(200L).build();
        var file = new MockMultipartFile("file", "new.mp4", "video/mp4", new byte[200]);

        when(lessonRepository.findById(1)).thenReturn(Optional.of(lesson));
        when(moduleRepository.findById(10)).thenReturn(Optional.of(module));
        when(courseRepository.findById(100)).thenReturn(Optional.of(tenantCourse));
        when(attachmentRepository.findById(20)).thenReturn(Optional.of(oldAttachment));
        when(attachmentRepository.findById(21)).thenReturn(Optional.of(savedAttachment));
        when(fileService.saveFile(file, "academy")).thenReturn("new.mp4");
        when(attachmentRepository.save(any(Attachment.class))).thenReturn(savedAttachment);
        when(lessonRepository.save(any(AcademyLesson.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.uploadLessonFile(1, file);

        verify(quotaValidator).assertCanStoreBytes(42, 200L, 100L);
        verify(fileService).deleteFile("old.mp4");
        verify(lessonRepository).save(argThat(updated ->
                updated.getAttachmentId().equals(21)
                        && updated.getLessonType() == AcademyLessonType.VIDEO
                        && "new.mp4".equals(updated.getVideoUrl())));
    }
}
