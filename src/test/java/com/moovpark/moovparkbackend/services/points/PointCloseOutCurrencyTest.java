package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PointCloseOutCurrencyTest {
    @Test void closeOutPassesProgramCurrencyWithTheRefundAmount() {
        var access = mock(PointsAccessGuard.class);
        var programs = mock(PointProgramService.class);
        var wallets = mock(PointWalletService.class);
        var entityManager = mock(EntityManager.class);
        var revenue = mock(RevenueLedgerService.class);
        var transactions = mock(PlatformTransactionManager.class);
        var walletRepository = mock(PointWalletRepository.class);
        var service = new PointCloseOutService(access, programs, wallets, mock(PointTopupService.class),
                null, null, entityManager, revenue, transactions, null, walletRepository, null);
        var ctx = new CallerContext(1, 1, true, null, null, true, "Root", "Root");
        when(access.requirePointsRoot(ctx)).thenReturn(Partner.builder().id(1).country("VN").build());
        when(programs.requireProgram(1)).thenReturn(PointProgram.builder().enabled(false).currencyCode("USD")
                .faceValue(new BigDecimal("1.234")).unitName("point").build());
        when(entityManager.createNativeQuery(anyString())).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            Query query = mock(Query.class, RETURNS_SELF);
            when(query.getSingleResult()).thenReturn(sql.contains("SUM(paid_balance)")
                    ? new Object[]{1L, 10L, 0L} : 0L);
            when(query.getResultList()).thenReturn(sql.contains("SELECT id FROM point_wallets") ? List.of(3) : List.of());
            return query;
        });
        when(transactions.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(wallets.refundAll(eq(3), eq(8), anyString(), anyString()))
                .thenReturn(PointLedgerEntry.builder().id(99).paidDelta(-10).bonusDelta(0).build());
        when(walletRepository.findById(3)).thenReturn(Optional.empty());

        var result = service.closeOut(ctx, 8, "closure");

        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.refundAmount()).isEqualByComparingTo("12.34");
        assertThat(result.refundedWallets()).isEqualTo(1);
        verify(revenue).recordPointRefund(eq(1), eq(99), eq(new BigDecimal("12.340")), anyString(), eq("USD"));
    }
}
