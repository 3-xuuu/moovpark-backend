package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** TC-H-09: lịch sử quét phải mang tên học viên để staff tra theo tên mà không phải gọi từng mã thẻ. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MoovPassHistoryStudentNameTest {

    @Mock MoovPassScanLogRepository scanLogRepository;
    @Mock StaffRepository staffRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock StudentRepository studentRepository;
    @InjectMocks MoovPassServiceImpl service;

    @Test
    void recentHistoryCarriesTheStudentNameOfEachKey() {
        Staff staff = new Staff();
        staff.setId(9);
        staff.setActive(true);
        when(staffRepository.findById(9)).thenReturn(Optional.of(staff));
        MoovPassKey key = new MoovPassKey();
        key.setId(1);
        key.setKeyCode("MP-1");
        key.setStudentId(5);
        MoovPassScanLog log = new MoovPassScanLog();
        log.setMoovPassKeyId(1);
        log.setMoovPassKey(key);
        when(scanLogRepository.findByStaffIdAndScannedDateRange(any(), any(), any())).thenReturn(List.of(log));
        Student student = new Student();
        student.setId(5);
        student.setFullName("Nguyen Van A");
        when(studentRepository.findAllById(any())).thenReturn(List.of(student));

        var res = service.getRecentCheckInHistory(9, 7);

        assertThat(res.logs().get(0).studentName()).isEqualTo("Nguyen Van A");
    }
}
