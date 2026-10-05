package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminPlanLimitRequests.UpdatePlanLimitRequest;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.repositories.PlanLimitRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminPlanLimitControllerStorageTest {

    @Test
    void systemAdminCanChangeSharedStorageLimitWithoutDeployingAgain() {
        SubscriptionPlanRepository planRepository = mock(SubscriptionPlanRepository.class);
        PlanLimitRepository limitRepository = mock(PlanLimitRepository.class);
        AdminPlanLimitController controller = new AdminPlanLimitController(planRepository, limitRepository);

        SubscriptionPlan plan = SubscriptionPlan.builder()
                .id(1)
                .code("TRIAL")
                .displayName("Pioneer 1 năm")
                .sortOrder(1)
                .build();
        PlanLimit limit = PlanLimit.builder().planId(1).maxStorageMb(5120).build();
        when(planRepository.findById(1)).thenReturn(Optional.of(plan));
        when(limitRepository.findByPlanId(1)).thenReturn(Optional.of(limit));
        when(limitRepository.save(any(PlanLimit.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdatePlanLimitRequest request = new UpdatePlanLimitRequest(
                null, null, null, null, null, null, null, null,
                6144, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);

        var response = controller.updateLimit(1, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().maxStorageMb()).isEqualTo(6144);
        verify(limitRepository).save(limit);
    }
}
