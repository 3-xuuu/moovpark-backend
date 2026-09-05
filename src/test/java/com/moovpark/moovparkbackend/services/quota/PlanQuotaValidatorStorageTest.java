package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class PlanQuotaValidatorStorageTest {

    private static final long MB = 1024L * 1024L;

    private MessageRepository messageRepository;
    private AttachmentRepository attachmentRepository;
    private TenantStorageObjectRepository storageObjectRepository;
    private PlanQuotaValidator validator;

    @BeforeEach
    void setUp() {
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        PlanLimitRepository planLimitRepository = mock(PlanLimitRepository.class);
        messageRepository = mock(MessageRepository.class);
        attachmentRepository = mock(AttachmentRepository.class);
        storageObjectRepository = mock(TenantStorageObjectRepository.class);

        Partner root = Partner.builder().id(42).planName("Trial").build();
        when(partnerRepository.findById(42)).thenReturn(Optional.of(root));
        when(planLimitRepository.findByPlanCode("TRIAL"))
                .thenReturn(Optional.of(PlanLimit.builder().maxStorageMb(5120).build()));

        validator = new PlanQuotaValidator(
                partnerRepository,
                planLimitRepository,
                mock(StudentRepository.class),
                mock(TeacherRepository.class),
                mock(StaffRepository.class),
                mock(ClassRepository.class),
                mock(AcademicProgramRepository.class),
                messageRepository,
                attachmentRepository,
                storageObjectRepository,
                mock(JobPostRepository.class));
    }

    @Test
    void usageCombinesChatAcademicAndTenantAcademyFiles() {
        when(messageRepository.sumAttachmentBytesByRootScope(42)).thenReturn(2 * MB);
        when(attachmentRepository.sumAcademicLessonBytesByRootScope(AttachableType.LESSON, 42))
                .thenReturn(3 * MB);
        when(attachmentRepository.sumTenantAcademyLessonBytesByRootScope(AttachableType.ACADEMY_LESSON, 42))
                .thenReturn(4 * MB);
        when(storageObjectRepository.sumBytesByRootTenantId(42)).thenReturn(5 * MB);

        var quota = validator.resolve(QuotaResource.ATTACHMENT_STORAGE_MB, 42);

        assertThat(quota.current()).isEqualTo(14);
    }

    @Test
    void uploadIsRejectedWhenIncomingFileWouldCrossFiveGb() {
        when(messageRepository.sumAttachmentBytesByRootScope(42)).thenReturn(4_000 * MB);
        when(attachmentRepository.sumAcademicLessonBytesByRootScope(AttachableType.LESSON, 42))
                .thenReturn(1_000 * MB);

        assertThatThrownBy(() -> validator.assertCanStoreBytes(42, 121 * MB, 0))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("5120 MB");
    }

    @Test
    void replacementSubtractsOldFileBeforeCheckingProjectedUsage() {
        when(messageRepository.sumAttachmentBytesByRootScope(42)).thenReturn(5_000 * MB);

        assertThatCode(() -> validator.assertCanStoreBytes(42, 200 * MB, 100 * MB))
                .doesNotThrowAnyException();
    }
}
