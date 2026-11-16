package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PointMoovPassQuoteTest {

    @Mock MoovPassTopUpRequestRepository requests;
    @InjectMocks PointMoovPassPayService service;
    final PointOwnerResolver.Owner owner = new PointOwnerResolver.Owner(1, PointWalletOwnerType.PARENT, 10, 100, "Parent");

    /** Yêu cầu chưa duyệt chưa có giá chốt (totalAmount = null): báo lỗi nghiệp vụ 400, không NPE → 500. */
    @Test
    void quoteBeforeApprovalIsBusinessErrorNotServerError() {
        var request = MoovPassTopUpRequest.builder().id(6).parentId(10).partnerId(1)
                .status(MoovPassTopUpRequestStatus.PENDING).build();
        when(requests.findById(6)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.quotePoints(owner, 6)).isInstanceOf(BusinessException.class);
    }
}
