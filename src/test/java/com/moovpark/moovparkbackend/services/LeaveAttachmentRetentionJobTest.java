package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A13-04: ảnh đính kèm đơn nghỉ bị xoá sau số ngày theo chính sách (mặc định 90) kể từ buổi học. */
class LeaveAttachmentRetentionJobTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 20);

    private PartnerRepository partners;
    private LeaveRequestRepository leaves;
    private AcademicPolicyService policies;
    private FileService files;
    private LeaveAttachmentRetentionJob job;

    @BeforeEach
    void setUp() {
        partners = mock(PartnerRepository.class);
        leaves = mock(LeaveRequestRepository.class);
        policies = mock(AcademicPolicyService.class);
        files = mock(FileService.class);
        TenantClock clock = mock(TenantClock.class);
        when(clock.today(anyInt())).thenReturn(TODAY);
        when(partners.findByParentIdIsNull()).thenReturn(List.of(Partner.builder().id(1).build()));
        when(policies.intValue(eq(1), any(), any(), eq("privacy"), eq("leaveAttachmentRetentionDays"), anyInt()))
                .thenAnswer(inv -> inv.getArgument(5));
        job = new LeaveAttachmentRetentionJob(partners, leaves, policies, clock, files);
    }

    private LeaveRequest leaveWithFile() {
        LeaveRequest lr = new LeaveRequest();
        lr.setAttachmentUrl("leave-requests/a.jpg");
        return lr;
    }

    @Test
    void deletesTheFileAndClearsTheUrlUsingTheDefaultNinetyDayCutoff() {
        LeaveRequest lr = leaveWithFile();
        when(leaves.findExpiredAttachmentsInRootScope(1, TODAY.minusDays(90))).thenReturn(List.of(lr));

        assertThat(job.purgeExpiredAttachments()).isEqualTo(1);

        verify(files).deleteFile("leave-requests/a.jpg");
        assertThat(lr.getAttachmentUrl()).isNull();
        verify(leaves).save(lr);
    }

    @Test
    void keepsTheUrlWhenTheFileCannotBeDeletedSoTheNextRunRetries() {
        LeaveRequest lr = leaveWithFile();
        when(leaves.findExpiredAttachmentsInRootScope(1, TODAY.minusDays(90))).thenReturn(List.of(lr));
        doThrow(new RuntimeException("gcs down")).when(files).deleteFile(any());

        assertThat(job.purgeExpiredAttachments()).isZero();

        assertThat(lr.getAttachmentUrl()).isEqualTo("leave-requests/a.jpg");
        verify(leaves, never()).save(any());
    }

    @Test
    void zeroDaysMeansKeepForever() {
        when(policies.intValue(eq(1), any(), any(), eq("privacy"), eq("leaveAttachmentRetentionDays"), anyInt()))
                .thenReturn(0);

        assertThat(job.purgeExpiredAttachments()).isZero();

        verify(leaves, never()).findExpiredAttachmentsInRootScope(any(), any());
    }
}
