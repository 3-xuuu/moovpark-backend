package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PointTopupCurrencyTest {
    @Mock PointTopupRepository topupRepository;
    @Mock PointWalletRepository walletRepository;
    @Mock PointWalletService walletService;
    @Mock PointProgramRepository programRepository;
    @Mock PointOwnerResolver ownerResolver;
    @Mock InvoiceRepository invoiceRepository;
    @Mock RevenueLedgerService revenueLedgerService;
    @Mock PointReceiptNumberService receiptNumberService;
    @InjectMocks PointTopupService service;

    @Test void receiptUsesTopupSnapshotAfterProgramCurrencyChanges() {
        var topup = PointTopup.builder().id(4).rootPartnerId(1).walletId(3).currencyCode("usd")
                .amount(new BigDecimal("12.34")).paidPoints(10).bonusPoints(0)
                .status(PointTopupStatus.PENDING).build();
        when(topupRepository.findByIdForUpdate(4)).thenReturn(Optional.of(topup));
        when(walletRepository.findById(3)).thenReturn(Optional.of(PointWallet.builder().id(3)
                .ownerType(PointWalletOwnerType.PARENT).ownerId(7).build()));
        when(programRepository.findByRootPartnerId(1)).thenReturn(Optional.of(PointProgram.builder()
                .currencyCode("VND").topupVatRate(BigDecimal.ZERO).build()));
        when(receiptNumberService.next(1, 'T')).thenReturn("T-4");

        assertThat(service.applyManualPayment(4, ManualPaymentProof.builder().id(9).build())).isTrue();

        var invoice = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoice.capture());
        assertThat(invoice.getValue().getCurrencyCode()).isEqualTo("USD");
        assertThat(invoice.getValue().getAmount()).isEqualByComparingTo("12.34");
        assertThat(invoice.getValue().getPointTopupId()).isEqualTo(4);
        assertThat(topup.getCurrencyCode()).isEqualTo("usd");
        assertThat(topup.getStatus()).isEqualTo(PointTopupStatus.PAID);
        verify(revenueLedgerService).recordPointTopup(topup);
    }
}
