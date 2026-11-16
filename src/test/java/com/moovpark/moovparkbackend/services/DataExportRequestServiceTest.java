package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.DataExportRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.DataExportRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** TC-C-17: xuất dữ liệu cá nhân là một yêu cầu có bản ghi và liên kết tải hết hạn, không phải tải trực tiếp. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DataExportRequestServiceTest {

    @Mock DataExportRequestRepository repository;
    @Mock StudentDataExportService exportService;
    @InjectMocks DataExportRequestService service;

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 16, 10, 0);

    @BeforeEach
    void setUp() {
        when(repository.save(any())).thenAnswer(i -> {
            DataExportRequest r = i.getArgument(0);
            if (r.getId() == null) r.setId(9);
            return r;
        });
        when(exportService.export(5)).thenReturn(Map.of("profile", "x"));
    }

    private Student child(int parentId) {
        Student s = new Student();
        s.setId(5);
        s.setParentId(parentId);
        return s;
    }

    @Test
    void creatingARequestRecordsItWithAnExpiry() {
        DataExportRequest r = service.create(child(7), 7, now);
        assertThat(r.getStatus()).isEqualTo(DataExportRequest.Status.READY);
        assertThat(r.getExpiresAt()).isEqualTo(now.plusHours(DataExportRequestService.TTL_HOURS));
    }

    @Test
    void onlyThePrimaryGuardianMayRequest() {
        assertThrows(ForbiddenException.class, () -> service.create(child(8), 7, now));
    }

    @Test
    void downloadWorksBeforeExpiryAndNotAfter() {
        DataExportRequest r = service.create(child(7), 7, now);
        when(repository.findById(9)).thenReturn(Optional.of(r));

        assertThat(service.download(9, 7, now.plusHours(1))).containsKey("profile");
        assertThrows(DataExportRequestService.ExpiredException.class,
                () -> service.download(9, 7, now.plusHours(DataExportRequestService.TTL_HOURS + 1)));
        assertThat(r.getStatus()).isEqualTo(DataExportRequest.Status.EXPIRED);
    }

    @Test
    void anotherParentCannotDownload() {
        DataExportRequest r = service.create(child(7), 7, now);
        when(repository.findById(9)).thenReturn(Optional.of(r));
        assertThrows(ResourceNotFoundException.class, () -> service.download(9, 99, now.plusHours(1)));
    }
}
