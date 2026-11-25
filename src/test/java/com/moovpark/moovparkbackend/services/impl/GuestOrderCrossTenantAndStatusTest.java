package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.UpdateGuestOrderStatusRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.repositories.GuestOrderRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TC-J-165: cross-tenant order id is 404 (no existence leak) and an invalid status does not leak the enum class. */
class GuestOrderCrossTenantAndStatusTest {

    private GuestOrderServiceImpl serviceWith(GuestOrderRepository repo) {
        // Only the order repository is exercised; every other collaborator is unused on these paths.
        GuestOrderServiceImpl service = mock(GuestOrderServiceImpl.class,
                org.mockito.Mockito.withSettings().defaultAnswer(org.mockito.Mockito.CALLS_REAL_METHODS));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "orderRepository", repo);
        return service;
    }

    @Test
    void statusUpdateOfAnotherTenantsOrderIsNotFound() {
        GuestOrderRepository repo = mock(GuestOrderRepository.class);
        GuestOrder order = new GuestOrder();
        order.setPartnerId(10);
        when(repo.findById(5)).thenReturn(Optional.of(order));

        assertThrows(ResourceNotFoundException.class,
                () -> serviceWith(repo).updateOrderStatus(5, 20, new UpdateGuestOrderStatusRequest("CANCELLED")));
    }

    @Test
    void invalidStatusIsCleanBadRequestWithoutJavaClassName() {
        BusinessException ex = assertThrows(BusinessException.class, () -> GuestOrderServiceImpl.parseStatus("BOGUS"));
        assertFalse(ex.getMessage().contains("com.moovpark"));
        assertFalse(ex.getMessage().contains("No enum constant"));
        assertEquals(com.moovpark.moovparkbackend.models.enums.GuestOrderStatus.CANCELLED,
                GuestOrderServiceImpl.parseStatus("cancelled"));
    }
}
