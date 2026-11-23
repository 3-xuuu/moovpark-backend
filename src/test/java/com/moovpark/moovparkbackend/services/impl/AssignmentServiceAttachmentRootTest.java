package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.PrivateFileService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AssignmentServiceAttachmentRootTest {

    /**
     * Giáo viên đính kèm file khi tạo bài tập: assignment vừa save chỉ có classScheduleId, quan hệ
     * classSchedule chưa nạp. Root tenant phải suy ra từ classScheduleId, không được null
     * (private_files.root_tenant_id NOT NULL -> 500).
     */
    @Test
    void attachmentRootTenantIsResolvedFromClassScheduleId() {
        AssignmentRepository assignments = mock(AssignmentRepository.class);
        ClassScheduleRepository schedules = mock(ClassScheduleRepository.class);
        ClassRepository classes = mock(ClassRepository.class);
        PartnerRepository partners = mock(PartnerRepository.class);
        PrivateFileService privateFiles = mock(PrivateFileService.class);
        AssignmentServiceImpl service = new AssignmentServiceImpl(assignments,
                mock(AssignmentSubmissionRepository.class), mock(AttachmentRepository.class),
                mock(StudentClassRepository.class), mock(FileService.class), privateFiles,
                classes, schedules, partners, new ObjectMapper());

        Assignment saved = new Assignment();
        saved.setId(7);
        saved.setClassScheduleId(33);
        when(assignments.save(any())).thenReturn(saved);
        when(assignments.findById(7)).thenReturn(Optional.of(saved));
        ClassSchedule schedule = new ClassSchedule();
        schedule.setClassId(5);
        when(schedules.findById(33)).thenReturn(Optional.of(schedule));
        ClassEntity clazz = new ClassEntity();
        clazz.setPartnerId(57);
        when(classes.findById(5)).thenReturn(Optional.of(clazz));
        Partner branch = new Partner();
        branch.setId(57);
        branch.setParentId(56);
        when(partners.findById(57)).thenReturn(Optional.of(branch));
        when(privateFiles.save(any(), eq("assignments"), any(), anyInt())).thenReturn("/api/files/private/x");

        service.createAssignment("{\"classScheduleId\":33,\"teacherId\":1,\"title\":\"t\"}",
                List.of(new MockMultipartFile("files", "a.pdf", "application/pdf", new byte[]{1})));

        verify(privateFiles).save(any(), eq("assignments"), eq(56), eq(14));
    }
}
