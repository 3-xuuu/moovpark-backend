package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import com.moovpark.moovparkbackend.repositories.DataDeletionRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** TC-C-17: approving a deletion refuses while the student has DUE charges unless explicitly acknowledged. */
class DataDeletionRequestApproveOpenChargesTest {

    DataDeletionRequestRepository requests = mock(DataDeletionRequestRepository.class);
    StudentRepository students = mock(StudentRepository.class);
    TuitionChargeRepository charges = mock(TuitionChargeRepository.class);
    DataDeletionRequestServiceImpl service;
    Student student = new Student();

    @BeforeEach
    void setUp() {
        service = new DataDeletionRequestServiceImpl(requests, null, students, charges,
                mock(com.moovpark.moovparkbackend.services.AiServiceClient.class),
                mock(com.moovpark.moovparkbackend.services.FileService.class));
        EntityManager em = mock(EntityManager.class);
        Query q = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(q);
        when(q.setParameter(anyString(), any())).thenReturn(q);
        when(q.getResultList()).thenReturn(List.of());
        ReflectionTestUtils.setField(service, "entityManager", em);

        DataDeletionRequest r = new DataDeletionRequest();
        r.setId(7);
        r.setStudentId(5);
        r.setRootTenantId(1);
        r.setStatus(DataDeletionRequestStatus.PENDING);
        when(requests.findById(7)).thenReturn(Optional.of(r));
        when(requests.save(any())).thenAnswer(i -> i.getArgument(0));
        student.setId(5);
        student.setFullName("Real Name");
        when(students.findById(5)).thenReturn(Optional.of(student));
    }

    @Test
    void refusesWhenDueChargesAndNotAcknowledged() {
        when(charges.summarizeDueByStudent(5)).thenReturn(List.<Object[]>of(
                new Object[]{"VND", 2L, new BigDecimal("1500000.00")}));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.approveAndAnonymize(7, 1, 9, "ok", false));

        assertEquals("OPEN_CHARGES_REQUIRE_CONFIRMATION", ex.getErrorCode());
        assertEquals(2L, ex.getProperties().get("openChargeCount"));
        @SuppressWarnings("unchecked")
        var list = (List<Map<String, Object>>) ex.getProperties().get("openCharges");
        assertEquals("VND", list.get(0).get("currencyCode"));
        assertEquals(new BigDecimal("1500000.00"), list.get(0).get("total"));
        assertEquals("Real Name", student.getFullName());
        verify(students, never()).save(any());
        verify(requests, never()).save(any());
    }

    @Test
    void warnsInsteadOfFailingWhenCurrencyIsNullOrTotalIsNotBigDecimal() {
        // Legacy DUE rows may have no currency_code and a SUM may come back as Long/Double: still a 400 warning, never a 500.
        when(charges.summarizeDueByStudent(5)).thenReturn(List.<Object[]>of(
                new Object[]{null, 1L, 250000L},
                new Object[]{"USD", 3L, 12.5d}));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.approveAndAnonymize(7, 1, 9, "ok", false));

        assertEquals("OPEN_CHARGES_REQUIRE_CONFIRMATION", ex.getErrorCode());
        assertEquals(4L, ex.getProperties().get("openChargeCount"));
        @SuppressWarnings("unchecked")
        var list = (List<Map<String, Object>>) ex.getProperties().get("openCharges");
        assertEquals(2, list.size());
        assertEquals(null, list.get(0).get("currencyCode"));
        assertEquals(new BigDecimal("250000"), list.get(0).get("total"));
        assertEquals(new BigDecimal("12.5"), list.get(1).get("total"));
    }

    @Test
    void proceedsWhenAcknowledged() {
        var out = service.approveAndAnonymize(7, 1, 9, "ok", true);

        assertEquals(DataDeletionRequestStatus.COMPLETED, out.getStatus());
        assertEquals("Học viên đã xoá #5", student.getFullName());
        verify(charges, never()).summarizeDueByStudent(any());
    }

    @Test
    void proceedsWithoutFlagWhenNoOpenCharges() {
        when(charges.summarizeDueByStudent(5)).thenReturn(List.of());

        var out = service.approveAndAnonymize(7, 1, 9, null, false);

        assertEquals(DataDeletionRequestStatus.COMPLETED, out.getStatus());
    }
}
