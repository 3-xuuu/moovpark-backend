package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.points.PointWalletService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness = Strictness.LENIENT)
class LegacyTuitionCreditServiceTest {
    @Mock PointTopupRepository topups; @Mock PointWalletRepository wallets; @Mock PointLedgerEntryRepository points;
    @Mock EnrollmentExitRepository exits; @Mock StudentRepository students; @Mock PartnerRepository partners;
    @Mock RevenueLedgerRepository revenue; @Mock TuitionCreditEntryRepository credits;
    @Mock TuitionCreditAccountRepository accounts; @Mock LegacyTuitionCreditMigrationRepository migrations;
    @Mock LegacyTuitionCreditConversionRepository conversions;
    @Mock LegacyPointAllocationReviewRepository allocationReviews;
    @Mock LegacyPointAllocationDisputeService disputes;
    @Mock LegacyPointAllocationCorrectionService corrections;
    @Mock PointWalletService walletService; @Mock EntityManager entityManager;
    @InjectMocks LegacyTuitionCreditService service;
    BigDecimal amount = new BigDecimal("10.01");
    PointTopup topup = PointTopup.builder().id(10).rootPartnerId(1).walletId(20).channel(PointTopupChannel.CREDIT)
            .status(PointTopupStatus.PAID).amount(amount).currencyCode("USD").paidPoints(100).build();
    PointWallet wallet = PointWallet.builder().id(20).rootPartnerId(1).ownerType(PointWalletOwnerType.PARENT).paidBalance(100).build();
    EnrollmentExit exit = EnrollmentExit.builder().id(30).studentId(5).partnerId(2).pointTopupId(10)
            .outcome(ExitOutcome.WALLET_CREDIT).amountReturned(amount).build();
    RevenueLedger original = RevenueLedger.builder().id(40).complexId(1).custodianNodeId(1).sourceRefId(10)
            .sourceType(RevenueSourceType.POINT_TOPUP).grossAmount(amount).complexNet(amount).zoneNet(BigDecimal.ZERO).build();
    @BeforeEach void setup() {
        when(topups.findById(10)).thenReturn(Optional.of(topup));when(topups.findByIdForUpdate(10)).thenReturn(Optional.of(topup));
        when(wallets.findById(20)).thenReturn(Optional.of(wallet));
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(PointLedgerEntry.builder().id(1).walletId(20)
                .entryType(PointLedgerEntryType.TOPUP).paidDelta(100).paidAfter(100).refId(10).build()));
        when(exits.findByPointTopupId(10)).thenReturn(List.of(exit));
        when(students.findById(5)).thenReturn(Optional.of(Student.builder().id(5).rootTenantId(1).build()));
        Partner seller = mock(Partner.class);when(seller.resolveTenantRootId()).thenReturn(1);
        when(partners.findById(2)).thenReturn(Optional.of(seller));
        when(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_TOPUP,10)).thenReturn(List.of(original));
        when(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.ENROLLMENT_REFUND,30))
                .thenReturn(List.of(RevenueLedger.builder().id(41).complexId(1).zoneId(2).grossAmount(amount.negate()).build()));
        when(revenue.refundedForOriginal(40)).thenReturn(BigDecimal.ZERO);
        when(revenue.findByIdForUpdate(40)).thenReturn(Optional.of(original));
        var account = new TuitionCreditAccount();
        org.springframework.test.util.ReflectionTestUtils.setField(account,"studentId",5);
        org.springframework.test.util.ReflectionTestUtils.setField(account,"rootTenantId",1);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(account));
        when(walletService.migrateTuitionCredit(20,100,10,99)).thenReturn(PointLedgerEntry.builder().id(50).build());
        when(revenue.save(any())).thenAnswer(i -> {RevenueLedger r=i.getArgument(0);r.setId(60);return r;});
        when(credits.save(any())).thenAnswer(i -> {TuitionCreditEntry c=i.getArgument(0);c.setId(70);return c;});
        when(migrations.save(any())).thenAnswer(i -> i.getArgument(0));
        when(conversions.save(any())).thenAnswer(i -> i.getArgument(0));
        when(walletService.migrateTuitionCredit(eq(20),anyInt(),eq(10),eq(99),anyString()))
                .thenReturn(PointLedgerEntry.builder().id(50).build());
    }
    @Test void previewDoesNotWriteMoney() {
        assertThat(service.preview(1,10).status()).isEqualTo("READY");
        verifyNoInteractions(walletService, accounts);verify(credits,never()).save(any());verify(revenue,never()).save(any());
    }
    @Test void disputedWalletCannotReceiveAnotherConversion() {
        when(disputes.isDisputed(20)).thenReturn(true);
        var dispute=new LegacyPointAllocationDisputeService.Dispute(20,3,"archive/correction-1","Wrong source",99,
                java.time.LocalDateTime.of(2026,10,27,10,0));
        when(disputes.current(20)).thenReturn(dispute);
        assertThat(service.pointHistory(1,10).dispute()).isEqualTo(dispute);
        assertThat(service.preview(1,10).reason()).isEqualTo("LEGACY_CREDIT_DISPUTED");
        assertThatThrownBy(() -> service.migrate(1,10,"a".repeat(64),99))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("LEGACY_CREDIT_DISPUTED");
        verifyNoInteractions(walletService,credits,accounts);
    }
    @Test void convertsExactHistoricalAmountAndKeepsCustodian() {
        var quote=service.preview(1,10);
        assertThat(service.migrate(1,10,quote.quoteHash(),99).status()).isEqualTo("MIGRATED");
        verify(walletService).migrateTuitionCredit(20,100,10,99);
        verify(revenue).save(argThat(r -> r.getSourceType()==RevenueSourceType.POINT_CREDIT_MIGRATION
                && r.getCurrencyCode()==null && r.getReversesEntryId()==40 && r.getGrossAmount().compareTo(new BigDecimal("-10.01"))==0
                && r.getCashMovementAmount()!=null && r.getCashMovementAmount().signum()==0
                && r.getComplexNet().compareTo(new BigDecimal("-10.01"))==0));
        verify(credits).save(argThat(c -> c.getSourceRevenueId()==40 && c.getExitId()==30 && c.getStudentId()==5
                && c.getCustodianNodeId()==1 && "USD".equals(c.getCurrencyCode()) && c.getAmount().compareTo(amount)==0));
        verify(migrations).save(argThat(m -> quote.quoteHash().equals(m.getQuoteHash())));
        var order=inOrder(topups,entityManager,walletService,migrations);
        order.verify(topups).findByIdForUpdate(10);order.verify(entityManager).refresh(wallet,LockModeType.PESSIMISTIC_WRITE);
        order.verify(entityManager).refresh(original,LockModeType.PESSIMISTIC_WRITE);
        order.verify(walletService).migrateTuitionCredit(20,100,10,99);order.verify(migrations).save(any());
    }
    @Test void staleQuoteCannotDebit() {
        assertThatThrownBy(() -> service.migrate(1,10,"old",99)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(walletService,accounts);
    }
    @Test void conversionCopiesKnownOriginalCurrency() {
        original.setCurrencyCode("USD");
        var quote = service.preview(1,10);
        service.migrate(1,10,quote.quoteHash(),99);
        verify(revenue).save(argThat(row -> "USD".equals(row.getCurrencyCode())
                && row.getGrossAmount().compareTo(new BigDecimal("-10.01")) == 0));
    }
    @Test void replayUsesRecordedMigrationEvenIfWalletLaterChanges() {
        when(migrations.findById(10)).thenReturn(Optional.of(LegacyTuitionCreditMigration.builder()
                .topupId(10).exitId(30).amount(amount).currencyCode("USD").points(100).build()));
        assertThat(service.migrate(1,10,"old",99).status()).isEqualTo("MIGRATED");
        verifyNoInteractions(walletService,credits,revenue,accounts);
    }
    @Test void fullMigrationReplayRequiresItsRecordedQuote() {
        when(migrations.findById(10)).thenReturn(Optional.of(LegacyTuitionCreditMigration.builder()
                .topupId(10).exitId(30).amount(amount).currencyCode("USD").points(100)
                .quoteHash("a".repeat(64)).build()));

        assertThat(service.migrate(1,10,"a".repeat(64),99).status()).isEqualTo("MIGRATED");
        assertThatThrownBy(() -> service.migrate(1,10,"b".repeat(64),99))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("LEGACY_CREDIT_QUOTE_CHANGED");
        verifyNoInteractions(walletService,credits,revenue,accounts);
    }
    @Test void wrongTenantCannotEvenReplay() {
        assertThatThrownBy(() -> service.migrate(2,10,"old",99)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(walletService,wallets,migrations);
    }
    @Test void missingExitAndExistingCreditAreReported() {
        when(exits.findByPointTopupId(10)).thenReturn(List.of());
        assertThat(service.preview(1,10).reason()).isEqualTo("EXIT_LINK_MISSING_OR_DUPLICATED");
        when(exits.findByPointTopupId(10)).thenReturn(List.of(exit));
        when(credits.findByExitIdOrderByIdAsc(30)).thenReturn(List.of(TuitionCreditEntry.builder().id(70).entryType("EXIT_CREDIT").build()));
        assertThat(service.preview(1,10).status()).isEqualTo("REVIEW_REQUIRED");
    }
    @Test void missingOriginalRefundCannotCreateNewCredit() {
        when(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.ENROLLMENT_REFUND,30)).thenReturn(List.of());
        assertThat(service.preview(1,10).reason()).isEqualTo("ENROLLMENT_REFUND_MISMATCH");
    }
    @Test void wrongCurrencyMinorUnitAndCustodianAreBlocked() {
        topup.setCurrencyCode("VND");assertThat(service.preview(1,10).reason()).isEqualTo("CURRENCY_OR_MINOR_UNIT_MISMATCH");
        topup.setCurrencyCode("USD");original.setCustodianNodeId(null);
        assertThat(service.preview(1,10).reason()).isEqualTo("POINT_REVENUE_MISMATCH_OR_DISPOSED");
    }
    @Test void sourceDispositionAfterPreviewBlocksConversion() {
        var quote=service.preview(1,10);when(revenue.refundedForOriginal(40)).thenReturn(BigDecimal.ZERO,BigDecimal.ONE);
        assertThatThrownBy(() -> service.migrate(1,10,quote.quoteHash(),99)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(walletService);
    }
    @Test void ledgerFailurePropagatesForTransactionRollback() {
        var quote=service.preview(1,10);doThrow(new IllegalStateException("database failure")).when(credits).save(any());
        assertThatThrownBy(() -> service.migrate(1,10,quote.quoteHash(),99)).isInstanceOf(IllegalStateException.class);
        verify(migrations,never()).save(any());
    }

    private PointLedgerEntry point(int id,PointLedgerEntryType type,int delta,int after,int ref) {
        return PointLedgerEntry.builder().id(id).walletId(20).entryType(type).paidDelta(delta).paidAfter(after).refId(ref).build();
    }
    @Test void convertsOnlyProvableUnspentPointsAndUsesNewReceipt() {
        wallet.setPaidBalance(60);
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(point(1,PointLedgerEntryType.TOPUP,100,100,10),
                point(2,PointLedgerEntryType.REDEEM,-40,60,500)));
        var quote=service.preview(1,10);
        assertThat(quote.status()).isEqualTo("READY");assertThat(quote.points()).isEqualTo(60);
        assertThat(quote.amount()).isEqualByComparingTo("6.00");
        service.migrate(1,10,quote.quoteHash(),99);
        verify(walletService).migrateTuitionCredit(20,60,10,99,"tuition-credit-part-10-2");
        verify(credits).save(argThat(c -> "LEGACY_POINT_CREDIT".equals(c.getEntryType()) && c.getPointMigrationLedgerId()==50
                && c.getAmount().compareTo(new BigDecimal("6.00"))==0));
        verify(conversions).save(argThat(c -> c.getPoints()==60 && c.getQuoteHash().equals(quote.quoteHash())));
        verify(migrations,never()).save(any());
    }
    @Test void laterOrderCancellationRestoresOnlyOriginalConsumedPointsAndPreservesFinalCent() {
        wallet.setPaidBalance(40);
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(point(1,PointLedgerEntryType.TOPUP,100,100,10),
                point(2,PointLedgerEntryType.REDEEM,-40,60,500),point(3,PointLedgerEntryType.CREDIT_MIGRATION,-60,0,10),
                point(4,PointLedgerEntryType.REDEEM_VOID,40,40,500)));
        var receipt=LegacyTuitionCreditConversion.builder().pointLedgerId(3).creditEntryId(70).revenueLedgerId(60)
                .topupId(10).exitId(30).points(60).amount(new BigDecimal("6.00")).build();
        when(conversions.findByTopupIdOrderByPointLedgerIdAsc(10)).thenReturn(List.of(receipt));
        when(conversions.findById(3)).thenReturn(Optional.of(receipt));
        when(credits.findByExitIdOrderByIdAsc(30)).thenReturn(List.of(TuitionCreditEntry.builder().id(70)
                .pointMigrationLedgerId(3).entryType("LEGACY_POINT_CREDIT").amount(new BigDecimal("6.00")).build()));
        when(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_CREDIT_MIGRATION,10))
                .thenReturn(List.of(RevenueLedger.builder().id(60).grossAmount(new BigDecimal("-6.00")).build()));
        when(revenue.refundedForOriginal(40)).thenReturn(new BigDecimal("6.00"));
        var quote=service.preview(1,10);
        assertThat(quote.points()).isEqualTo(40);assertThat(quote.amount()).isEqualByComparingTo("4.01");
        service.migrate(1,10,quote.quoteHash(),99);
        verify(walletService).migrateTuitionCredit(20,40,10,99,"tuition-credit-part-10-4");
    }
    @Test void partialQuoteReplayReturnsItsReceiptBeforeAnyFurtherSpend() {
        when(conversions.findByTopupIdAndQuoteHash(10,"old")).thenReturn(Optional.of(LegacyTuitionCreditConversion.builder()
                .points(60).amount(new BigDecimal("6.00")).currencyCode("USD").exitId(30).build()));
        assertThat(service.migrate(1,10,"old",99).amount()).isEqualByComparingTo("6.00");
        verifyNoInteractions(walletService,credits,revenue,accounts);
    }
    @Test void fullyRefundedPointsHaveNoConvertibleBalance() {
        wallet.setPaidBalance(0);
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(point(1,PointLedgerEntryType.TOPUP,100,100,10),
                point(2,PointLedgerEntryType.REFUND,-100,0,500)));
        var quote=service.preview(1,10);assertThat(quote.status()).isEqualTo("NO_REMAINING");assertThat(quote.amount()).isZero();
        assertThatThrownBy(() -> service.migrate(1,10,"old",99)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(walletService);
    }
    @Test void mixedSourcesRequireAllocationEvidenceRatherThanGuessingFifo() {
        wallet.setPaidBalance(160);
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(point(1,PointLedgerEntryType.TOPUP,100,100,10),
                point(2,PointLedgerEntryType.TOPUP,100,200,11),point(3,PointLedgerEntryType.REDEEM,-40,160,500)));
        assertThat(service.preview(1,10).reason()).isEqualTo("POINT_LOT_ALLOCATION_REQUIRED");
        var history=service.pointHistory(1,10).accounting();
        assertThat(history.entryId()).isEqualTo(3);assertThat(history.availableAtEntry()).containsEntry(10,100).containsEntry(11,100);
    }
    @Test void historicalMigrationDebitWithoutReceiptCannotHideMissingCredit() {
        wallet.setPaidBalance(60);
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(point(1,PointLedgerEntryType.TOPUP,100,100,10),
                point(2,PointLedgerEntryType.CREDIT_MIGRATION,-40,60,10)));
        assertThat(service.preview(1,10).reason()).isEqualTo("POINT_CONVERSION_RECEIPT_MISMATCH");
        assertThat(service.pointHistory(1,10).accounting().reason()).isEqualTo("POINT_CONVERSION_RECEIPT_MISMATCH");
    }
    @Test void historyDoesNotExposeWalletLinkedAcrossTenants() {
        wallet.setRootPartnerId(2);
        assertThatThrownBy(() -> service.pointHistory(1,10)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(points);
    }
    @Test void reviewedMixedDebitAllowsOnlyRemainingCreditToMove() {
        wallet.setPaidBalance(120);
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(List.of(point(1,PointLedgerEntryType.TOPUP,100,100,10),
                point(2,PointLedgerEntryType.TOPUP,100,200,11),point(3,PointLedgerEntryType.REDEEM,-80,120,500)));
        when(allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(20)).thenReturn(List.of(
                LegacyPointAllocationReview.builder().debitLedgerId(3).sourceTopupId(10).points(30).evidenceRef("receipt").build(),
                LegacyPointAllocationReview.builder().debitLedgerId(3).sourceTopupId(11).points(50).evidenceRef("receipt").build()));
        var quote=service.preview(1,10);assertThat(quote.status()).isEqualTo("READY");
        assertThat(quote.points()).isEqualTo(70);assertThat(quote.amount()).isEqualByComparingTo("7.00");
        service.migrate(1,10,quote.quoteHash(),99);
        verify(walletService).migrateTuitionCredit(20,70,10,99,"tuition-credit-part-10-3");
    }
}
