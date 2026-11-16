package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import com.moovpark.moovparkbackend.repositories.DataDeletionRequestRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DataDeletionRequestCancelTest {

    @Mock DataDeletionRequestRepository requestRepository;
    @Mock ParentRepository parentRepository;
    @InjectMocks DataDeletionRequestServiceImpl service;

    @BeforeEach
    void parent() {
        Parent p = new Parent();
        p.setId(10);
        when(parentRepository.findByUserId(100)).thenReturn(Optional.of(p));
        when(requestRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private DataDeletionRequest request(int parentId, DataDeletionRequestStatus status) {
        DataDeletionRequest r = new DataDeletionRequest();
        r.setId(7);
        r.setRequestedByParentId(parentId);
        r.setStatus(status);
        when(requestRepository.findById(7)).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    void parentCancelsOwnPendingRequest() {
        request(10, DataDeletionRequestStatus.PENDING);
        var out = service.cancel(100, 7);
        assertEquals(DataDeletionRequestStatus.CANCELLED, out.getStatus());
        assertNotNull(out.getResolvedAt());
    }

    @Test
    void cannotCancelSomeoneElsesRequest() {
        request(99, DataDeletionRequestStatus.PENDING);
        assertThrows(ForbiddenException.class, () -> service.cancel(100, 7));
    }

    @Test
    void cannotCancelOnceProcessed() {
        request(10, DataDeletionRequestStatus.COMPLETED);
        assertThrows(BusinessException.class, () -> service.cancel(100, 7));
    }
}
