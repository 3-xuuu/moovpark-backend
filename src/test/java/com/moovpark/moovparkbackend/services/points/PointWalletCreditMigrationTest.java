package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class PointWalletCreditMigrationTest {
    @Mock PointWalletRepository walletRepository;
    @Mock PointLedgerEntryRepository ledgerRepository;
    @Mock PointProgramService programService;
    @Mock PointBonusLotRepository lotRepository;
    @Mock EntityManager entityManager;
    @InjectMocks PointWalletService service;
    PointWallet wallet=PointWallet.builder().id(20).rootPartnerId(1).status(PointWalletStatus.LOCKED)
            .paidBalance(150).bonusBalance(7).build();
    private void wallet() {when(walletRepository.findById(20)).thenReturn(Optional.of(wallet));}

    @Test void debitsOnlyPaidBalanceWithoutProgramOrBonusExpiry() {
        wallet();when(ledgerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        var debit=service.migrateTuitionCredit(20,100,10,99);
        assertThat(debit.getEntryType()).isEqualTo(PointLedgerEntryType.CREDIT_MIGRATION);
        assertThat(debit.getPaidDelta()).isEqualTo(-100);assertThat(debit.getPaidAfter()).isEqualTo(50);
        assertThat(debit.getBonusDelta()).isZero();assertThat(debit.getBonusAfter()).isEqualTo(7);
        assertThat(debit.getRefId()).isEqualTo(10);assertThat(debit.getIdempotencyKey()).isEqualTo("w20:tuition-credit-10");
        verify(entityManager).refresh(wallet,LockModeType.PESSIMISTIC_WRITE);verifyNoInteractions(programService,lotRepository);
    }
    @Test void replayDoesNotDebitTwice() {
        wallet();var previous=PointLedgerEntry.builder().id(50).build();
        when(ledgerRepository.findByIdempotencyKey("w20:tuition-credit-10")).thenReturn(Optional.of(previous));
        assertThat(service.migrateTuitionCredit(20,100,10,99)).isSameAs(previous);
        assertThat(wallet.getPaidBalance()).isEqualTo(150);verify(walletRepository,never()).save(any());
    }
    @Test void insufficientAndNonpositiveAmountsCannotChangeBalance() {
        wallet();
        assertThatThrownBy(() -> service.migrateTuitionCredit(20,151,10,99)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.migrateTuitionCredit(20,0,10,99)).isInstanceOf(BusinessException.class);
        assertThat(wallet.getPaidBalance()).isEqualTo(150);verify(ledgerRepository,never()).save(any());
    }
}
