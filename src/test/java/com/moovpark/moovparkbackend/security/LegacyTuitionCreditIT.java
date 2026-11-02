package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.LegacyTuitionCreditService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class LegacyTuitionCreditIT extends RoleAuditTestSupport {
    @Autowired LegacyTuitionCreditService service;
    @Autowired PointWalletRepository wallets;
    @Autowired PointTopupRepository topups;
    @Autowired PointLedgerEntryRepository points;
    @Autowired EnrollmentExitRepository exits;
    @Autowired RevenueLedgerRepository revenue;
    @Autowired LegacyTuitionCreditMigrationRepository migrations;
    @Autowired LegacyTuitionCreditConversionRepository conversions;
    @Autowired com.moovpark.moovparkbackend.services.points.PointWalletService walletService;
    @Autowired com.moovpark.moovparkbackend.services.LegacyPointAllocationService allocationService;
    @Autowired LegacyPointAllocationReviewRepository allocationReviews;
    @Autowired JdbcTemplate jdbc;
    private record Fixture(Partner root, PointWallet wallet, PointTopup topup) {}

    private Fixture fixture() {
        var root=rootCenter("LegacyCredit");
        var parent=parentOf(root);
        int parentId=parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        var student=studentOf(root,parentId);var clazz=classOf(root);
        BigDecimal amount=new BigDecimal("10.01");
        var wallet=wallets.save(PointWallet.builder().rootPartnerId(root.getId()).ownerType(PointWalletOwnerType.PARENT)
                .ownerId(parentId).paidBalance(100).status(PointWalletStatus.LOCKED).build());
        var topup=topups.save(PointTopup.builder().rootPartnerId(root.getId()).walletId(wallet.getId())
                .channel(PointTopupChannel.CREDIT).status(PointTopupStatus.PAID).paidPoints(100).amount(amount).currencyCode("USD").build());
        points.save(PointLedgerEntry.builder().walletId(wallet.getId()).entryType(PointLedgerEntryType.TOPUP)
                .paidDelta(100).paidAfter(100).refId(topup.getId()).build());
        var exit=exits.save(EnrollmentExit.builder().partnerId(root.getId()).studentId(student.getId()).classId(clazz.getId())
                .exitType(EnrollmentExitType.WITHDRAWN).outcome(ExitOutcome.WALLET_CREDIT).paidAmount(amount)
                .suggestedAmount(amount).amountReturned(amount).pointTopupId(topup.getId()).reason("Legacy fixture").build());
        revenue.save(RevenueLedger.builder().complexId(root.getId()).custodianNodeId(root.getId())
                .sourceType(RevenueSourceType.POINT_TOPUP).sourceRefId(topup.getId()).occurredAt(java.time.LocalDateTime.now())
                .grossAmount(amount).complexNet(amount).zoneNet(BigDecimal.ZERO).build());
        revenue.save(RevenueLedger.builder().complexId(root.getId()).custodianNodeId(root.getId())
                .sourceType(RevenueSourceType.ENROLLMENT_REFUND).sourceRefId(exit.getId()).occurredAt(java.time.LocalDateTime.now())
                .grossAmount(amount.negate()).complexNet(amount.negate()).zoneNet(BigDecimal.ZERO).build());
        return new Fixture(root,wallet,topup);
    }
    private String path(Fixture f) {return "/api/admin/tenants/"+f.root().getId()+"/legacy-tuition-credits/"+f.topup().getId();}

    @Test void adminConvertsThroughHttpAndReplayCannotDebitTwice() throws Exception {
        var f=fixture();var admin=user("migration-admin",UserRole.SYSTEM_ADMIN);
        var preview=mockMvc.perform(get(path(f)).header("Authorization",bearer(admin))).andReturn();
        assertThat(preview.getResponse().getStatus()).as(body(preview)).isEqualTo(200);
        String hash=new ObjectMapper().readTree(body(preview)).get("quoteHash").asText();
        for(int i=0;i<2;i++) {
            var result=mockMvc.perform(post(path(f)+"/migrate").header("Authorization",bearer(admin))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"quoteHash\":\""+hash+"\"}")).andReturn();
            assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        }
        String wrongHash=(hash.charAt(0)=='a'?'b':'a')+hash.substring(1);
        var mismatched=mockMvc.perform(post(path(f)+"/migrate").header("Authorization",bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quoteHash\":\""+wrongHash+"\"}")).andReturn();
        assertThat(mismatched.getResponse().getStatus()).as(body(mismatched)).isEqualTo(400);
        assertThat(body(mismatched)).contains("LEGACY_CREDIT_QUOTE_CHANGED");
        assertThat(migrations.findById(f.topup().getId()).orElseThrow().getQuoteHash()).isEqualTo(hash);
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isZero();
        assertThat(points.findByWalletIdOrderByIdAsc(f.wallet().getId())).hasSize(2);
        assertThat(migrations.findById(f.topup().getId())).isPresent();
        // C12: turning point revenue into tuition credit reverses revenue but moves no cash.
        assertThat(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_CREDIT_MIGRATION,f.topup().getId()))
                .singleElement().satisfies(row -> {
                    assertThat(row.getGrossAmount().signum()).isNegative();
                    assertThat(row.getCashMovementAmount()).isNotNull().isEqualByComparingTo(BigDecimal.ZERO);
                });
    }
    @Test void ownerCannotReadOrExecuteOperationsMigration() throws Exception {
        var f=fixture();var owner=ownerUserOf(f.root());
        assertThat(mockMvc.perform(get(path(f)).header("Authorization",bearer(owner))).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(post(path(f)+"/migrate").header("Authorization",bearer(owner))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quoteHash\":\""+"a".repeat(64)+"\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }
    @Test void invalidActorRollsBackPointDebitRevenueAndAccountCreation() {
        var f=fixture();var quote=service.preview(f.root().getId(),f.topup().getId());
        assertThatThrownBy(() -> service.migrate(f.root().getId(),f.topup().getId(),quote.quoteHash(),-12345)).isInstanceOf(RuntimeException.class);
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(100);
        assertThat(points.findByWalletIdOrderByIdAsc(f.wallet().getId())).hasSize(1);
        assertThat(migrations.findById(f.topup().getId())).isEmpty();
        assertThat(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_CREDIT_MIGRATION,f.topup().getId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tuition_credit_ledger WHERE exit_id IN "
                + "(SELECT id FROM enrollment_exits WHERE point_topup_id=?)",Integer.class,f.topup().getId())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tuition_credit_accounts WHERE student_id IN "
                + "(SELECT student_id FROM enrollment_exits WHERE point_topup_id=?)",Integer.class,f.topup().getId())).isZero();
    }
    @Test void concurrentConversionsShareOneCommittedReceipt() throws Exception {
        var f=fixture();var quote=service.preview(f.root().getId(),f.topup().getId());
        var admin=user("migration-race",UserRole.SYSTEM_ADMIN);var start=new CountDownLatch(1);
        try(var executor=Executors.newFixedThreadPool(2)) {
            Callable<String> task=() -> {start.await();return service.migrate(f.root().getId(),f.topup().getId(),quote.quoteHash(),admin.getId()).status();};
            var a=executor.submit(task);var b=executor.submit(task);start.countDown();
            assertThat(a.get(20,TimeUnit.SECONDS)).isEqualTo("MIGRATED");assertThat(b.get(20,TimeUnit.SECONDS)).isEqualTo("MIGRATED");
        }
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isZero();
        assertThat(points.findByWalletIdOrderByIdAsc(f.wallet().getId())).hasSize(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tuition_credit_ledger WHERE exit_id=?",Integer.class,
                migrations.findById(f.topup().getId()).orElseThrow().getExitId())).isEqualTo(1);
    }

    private PointLedgerEntry spendForty(Fixture f) {
        f.wallet().setPaidBalance(60);wallets.save(f.wallet());
        return points.save(PointLedgerEntry.builder().walletId(f.wallet().getId()).entryType(PointLedgerEntryType.REDEEM)
                .paidDelta(-40).paidAfter(60).refId(12345).build());
    }
    @Test void partialConversionThenOrderReturnGetsOnlyOutstandingValueIncludingLastCent() {
        var f=fixture();var spent=spendForty(f);var admin=user("partial-admin",UserRole.SYSTEM_ADMIN);
        var first=service.preview(f.root().getId(),f.topup().getId());
        assertThat(first.points()).isEqualTo(60);assertThat(first.amount()).isEqualByComparingTo("6.00");
        service.migrate(f.root().getId(),f.topup().getId(),first.quoteHash(),admin.getId());
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isZero();
        walletService.voidRedeem(spent.getId(),admin.getId(),"return-historical-order","Order cancelled");
        // Retrying the first request returns its receipt and leaves the newly returned points alone.
        assertThat(service.migrate(f.root().getId(),f.topup().getId(),first.quoteHash(),admin.getId()).amount()).isEqualByComparingTo("6.00");
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(40);
        var second=service.preview(f.root().getId(),f.topup().getId());
        assertThat(second.points()).isEqualTo(40);assertThat(second.amount()).isEqualByComparingTo("4.01");
        service.migrate(f.root().getId(),f.topup().getId(),second.quoteHash(),admin.getId());
        var receipts=conversions.findByTopupIdOrderByPointLedgerIdAsc(f.topup().getId());
        assertThat(receipts).hasSize(2);
        assertThat(receipts.stream().map(LegacyTuitionCreditConversion::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("10.01");
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isZero();
        assertThat(migrations.findById(f.topup().getId())).isEmpty();
    }
    @Test void partialConversionFailureRollsBackAllThreeLedgers() {
        var f=fixture();spendForty(f);var quote=service.preview(f.root().getId(),f.topup().getId());
        assertThatThrownBy(() -> service.migrate(f.root().getId(),f.topup().getId(),quote.quoteHash(),-12345)).isInstanceOf(RuntimeException.class);
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(60);
        assertThat(points.findByWalletIdOrderByIdAsc(f.wallet().getId())).hasSize(2);
        assertThat(conversions.findByTopupIdOrderByPointLedgerIdAsc(f.topup().getId())).isEmpty();
        assertThat(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_CREDIT_MIGRATION,f.topup().getId())).isEmpty();
    }
    @Test void concurrentPartialConversionsCannotDuplicateCredit() throws Exception {
        var f=fixture();spendForty(f);var quote=service.preview(f.root().getId(),f.topup().getId());
        var admin=user("partial-race",UserRole.SYSTEM_ADMIN);var start=new CountDownLatch(1);
        try(var executor=Executors.newFixedThreadPool(2)) {
            Callable<String> task=() -> {start.await();return service.migrate(f.root().getId(),f.topup().getId(),quote.quoteHash(),admin.getId()).status();};
            var a=executor.submit(task);var b=executor.submit(task);start.countDown();
            assertThat(a.get(20,TimeUnit.SECONDS)).isEqualTo("MIGRATED");assertThat(b.get(20,TimeUnit.SECONDS)).isEqualTo("MIGRATED");
        }
        assertThat(conversions.findByTopupIdOrderByPointLedgerIdAsc(f.topup().getId())).hasSize(1);
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isZero();
    }
    @Test void historyEndpointIsAdminOnlyAndShowsExactRemainingPaidPoints() throws Exception {
        var f=fixture();spendForty(f);var admin=user("history-admin",UserRole.SYSTEM_ADMIN);
        var result=mockMvc.perform(get(path(f)+"/point-history").header("Authorization",bearer(admin))).andReturn();
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(new ObjectMapper().readTree(body(result)).get("accounting").get("remainingByTopup")
                .get(f.topup().getId().toString()).asInt()).isEqualTo(60);
        assertThat(mockMvc.perform(get(path(f)+"/point-history").header("Authorization",bearer(ownerUserOf(f.root()))))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    private record Mixed(Fixture original,PointTopup cash,PointLedgerEntry debit) {}
    private Mixed mixedDebit() {
        var f=fixture();
        var cash=topups.save(PointTopup.builder().rootPartnerId(f.root().getId()).walletId(f.wallet().getId())
                .channel(PointTopupChannel.COUNTER).status(PointTopupStatus.PAID).paidPoints(100)
                .amount(new BigDecimal("10.01")).currencyCode("USD").build());
        points.save(PointLedgerEntry.builder().walletId(f.wallet().getId()).entryType(PointLedgerEntryType.TOPUP)
                .paidDelta(100).paidAfter(200).refId(cash.getId()).build());
        var debit=points.save(PointLedgerEntry.builder().walletId(f.wallet().getId()).entryType(PointLedgerEntryType.REDEEM)
                .paidDelta(-80).paidAfter(120).refId(12345).build());
        f.wallet().setPaidBalance(120);wallets.save(f.wallet());
        return new Mixed(f,cash,debit);
    }
    private com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Request allocation(Mixed m) {
        var f=m.original();var history=service.pointHistory(f.root().getId(),f.topup().getId());
        return new com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Request(history.reviewHash(),"archive/receipt-12345",
                m.debit().getId(),java.util.List.of(new com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Portion(f.topup().getId(),30),
                        new com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Portion(m.cash().getId(),50)));
    }
    @Test void reviewedMixedSpendingCanMigrateAndLateCancellationKeepsCashPointsIntact() throws Exception {
        var mixed=mixedDebit();var f=mixed.original();var admin=user("allocation-admin",UserRole.SYSTEM_ADMIN);
        var request=allocation(mixed);var json=new ObjectMapper().writeValueAsString(request);
        for(int i=0;i<2;i++) {
            var result=mockMvc.perform(post(path(f)+"/allocation-reviews").header("Authorization",bearer(admin))
                    .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
            assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        }
        assertThat(allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(f.wallet().getId())).hasSize(2);
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(120);
        assertThat(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_CREDIT_MIGRATION,f.topup().getId())).isEmpty();
        var first=service.preview(f.root().getId(),f.topup().getId());
        assertThat(first.points()).isEqualTo(70);assertThat(first.amount()).isEqualByComparingTo("7.00");
        service.migrate(f.root().getId(),f.topup().getId(),first.quoteHash(),admin.getId());
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(50);
        walletService.voidRedeem(mixed.debit().getId(),admin.getId(),"return-reviewed-order","Order cancelled");
        var second=service.preview(f.root().getId(),f.topup().getId());
        assertThat(second.points()).isEqualTo(30);assertThat(second.amount()).isEqualByComparingTo("3.01");
        service.migrate(f.root().getId(),f.topup().getId(),second.quoteHash(),admin.getId());
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(100);
    }
    @Test void disputedAllocationCanBeCorrectedBeforeAnyCreditReceipt() throws Exception {
        var mixed=mixedDebit();var f=mixed.original();var admin=user("dispute-admin",UserRole.SYSTEM_ADMIN);
        var review=allocation(mixed);
        var recorded=mockMvc.perform(post(path(f)+"/allocation-reviews").header("Authorization",bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(new ObjectMapper().writeValueAsString(review))).andReturn();
        assertThat(recorded.getResponse().getStatus()).as(body(recorded)).isEqualTo(200);
        String quote=service.preview(f.root().getId(),f.topup().getId()).quoteHash();
        String dispute="{\"debitLedgerId\":"+mixed.debit().getId()
                +",\"evidenceRef\":\"archive/correction-1\",\"reason\":\"Allocation disputed\"}";
        for(int i=0;i<2;i++) {
            var result=mockMvc.perform(post(path(f)+"/allocation-disputes").header("Authorization",bearer(admin))
                    .contentType(MediaType.APPLICATION_JSON).content(dispute)).andReturn();
            assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        }
        var owner=mockMvc.perform(post(path(f)+"/allocation-disputes")
                .header("Authorization",bearer(ownerUserOf(f.root())))
                .contentType(MediaType.APPLICATION_JSON).content(dispute)).andReturn();
        assertThat(owner.getResponse().getStatus()).isEqualTo(403);
        var changed=mockMvc.perform(post(path(f)+"/allocation-disputes").header("Authorization",bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(dispute.replace("Allocation disputed","Different reason"))).andReturn();
        assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(400);
        assertThat(body(changed)).contains("ALLOCATION_DISPUTE_ALREADY_RECORDED");
        var history=mockMvc.perform(get(path(f)+"/point-history").header("Authorization",bearer(admin))).andReturn();
        assertThat(history.getResponse().getStatus()).as(body(history)).isEqualTo(200);
        var disputeRecord=new ObjectMapper().readTree(body(history)).get("dispute");
        assertThat(disputeRecord.get("debitLedgerId").asInt()).isEqualTo(mixed.debit().getId());
        assertThat(disputeRecord.get("evidenceRef").asText()).isEqualTo("archive/correction-1");
        assertThat(disputeRecord.get("reason").asText()).isEqualTo("Allocation disputed");
        assertThat(service.preview(f.root().getId(),f.topup().getId()).reason()).isEqualTo("LEGACY_CREDIT_DISPUTED");
        var blocked=mockMvc.perform(post(path(f)+"/migrate").header("Authorization",bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quoteHash\":\""+quote+"\"}")).andReturn();
        assertThat(blocked.getResponse().getStatus()).as(body(blocked)).isEqualTo(400);
        assertThat(body(blocked)).contains("LEGACY_CREDIT_DISPUTED");
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(120);
        assertThat(conversions.findByTopupIdOrderByPointLedgerIdAsc(f.topup().getId())).isEmpty();
        assertThat(allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(f.wallet().getId())).hasSize(2);
        var correction="{\"reviewHash\":\""+service.pointHistory(f.root().getId(),f.topup().getId()).reviewHash()
                +"\",\"evidenceRef\":\"archive/correction-2\",\"reason\":\"Verified replacement\",\"portions\":["
                +"{\"topupId\":"+f.topup().getId()+",\"points\":40},"
                +"{\"topupId\":"+mixed.cash().getId()+",\"points\":40}]}";
        for(int i=0;i<2;i++) {
            var corrected=mockMvc.perform(post(path(f)+"/allocation-corrections").header("Authorization",bearer(admin))
                    .contentType(MediaType.APPLICATION_JSON).content(correction)).andReturn();
            assertThat(corrected.getResponse().getStatus()).as(body(corrected)).isEqualTo(200);
            assertThat(body(corrected)).contains("archive/correction-2").contains("Verified replacement");
        }
        var forbidden=mockMvc.perform(post(path(f)+"/allocation-corrections")
                .header("Authorization",bearer(ownerUserOf(f.root())))
                .contentType(MediaType.APPLICATION_JSON).content(correction)).andReturn();
        assertThat(forbidden.getResponse().getStatus()).isEqualTo(403);
        var correctedHistory=new ObjectMapper().readTree(body(mockMvc.perform(get(path(f)+"/point-history")
                .header("Authorization",bearer(admin))).andReturn())).get("correction");
        assertThat(correctedHistory.get("debitLedgerId").asInt()).isEqualTo(mixed.debit().getId());
        assertThat(correctedHistory.get("portions")).hasSize(2);
        var ready=service.preview(f.root().getId(),f.topup().getId());
        assertThat(ready.status()).isEqualTo("READY");
        assertThat(ready.points()).isEqualTo(60);
        assertThat(ready.amount()).isEqualByComparingTo("6.00");
        service.migrate(f.root().getId(),f.topup().getId(),ready.quoteHash(),admin.getId());
        assertThat(conversions.findByTopupIdOrderByPointLedgerIdAsc(f.topup().getId())).hasSize(1);
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(60);
    }

    @Test void allocationCorrectionRejectsWalletAfterCreditReceipt() throws Exception {
        var mixed=mixedDebit();var f=mixed.original();var admin=user("correction-receipt-admin",UserRole.SYSTEM_ADMIN);
        var review=allocation(mixed);
        allocationService.review(f.root().getId(),f.topup().getId(),review,admin.getId());
        var ready=service.preview(f.root().getId(),f.topup().getId());
        service.migrate(f.root().getId(),f.topup().getId(),ready.quoteHash(),admin.getId());
        String dispute="{\"debitLedgerId\":"+mixed.debit().getId()
                +",\"evidenceRef\":\"archive/dispute-after-receipt\",\"reason\":\"Wrong source\"}";
        var disputed=mockMvc.perform(post(path(f)+"/allocation-disputes").header("Authorization",bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(dispute)).andReturn();
        assertThat(disputed.getResponse().getStatus()).as(body(disputed)).isEqualTo(200);
        String correction="{\"reviewHash\":\""+service.pointHistory(f.root().getId(),f.topup().getId()).reviewHash()
                +"\",\"evidenceRef\":\"archive/replacement\",\"reason\":\"Verified replacement\",\"portions\":["
                +"{\"topupId\":"+f.topup().getId()+",\"points\":40},"
                +"{\"topupId\":"+mixed.cash().getId()+",\"points\":40}]}";
        var blocked=mockMvc.perform(post(path(f)+"/allocation-corrections").header("Authorization",bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(correction)).andReturn();
        assertThat(blocked.getResponse().getStatus()).as(body(blocked)).isEqualTo(400);
        assertThat(body(blocked)).contains("ALLOCATION_CORRECTION_REQUIRES_COMPENSATION");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM legacy_point_allocation_corrections WHERE wallet_id=?",
                Integer.class,f.wallet().getId())).isZero();
    }
    @Test void ownerCannotAttestAllocation() throws Exception {
        var mixed=mixedDebit();var f=mixed.original();
        var result=mockMvc.perform(post(path(f)+"/allocation-reviews").header("Authorization",bearer(ownerUserOf(f.root())))
                .contentType(MediaType.APPLICATION_JSON).content(new ObjectMapper().writeValueAsString(allocation(mixed)))).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(403);
        assertThat(allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(f.wallet().getId())).isEmpty();
    }
    @Test void invalidEvidenceActorRollsBackEveryPortion() {
        var mixed=mixedDebit();var f=mixed.original();
        assertThatThrownBy(() -> allocationService.review(f.root().getId(),f.topup().getId(),allocation(mixed),-12345)).isInstanceOf(RuntimeException.class);
        assertThat(allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(f.wallet().getId())).isEmpty();
        assertThat(wallets.findById(f.wallet().getId()).orElseThrow().getPaidBalance()).isEqualTo(120);
    }
    @Test void competingAttestationsCannotOverwriteEachOther() throws Exception {
        var mixed=mixedDebit();var f=mixed.original();var original=allocation(mixed);var admin=user("allocation-race",UserRole.SYSTEM_ADMIN);
        var competing=new com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Request(original.reviewHash(),"archive/other-receipt",
                mixed.debit().getId(),java.util.List.of(new com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Portion(f.topup().getId(),40),
                        new com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Portion(mixed.cash().getId(),40)));
        var start=new CountDownLatch(1);
        try(var executor=Executors.newFixedThreadPool(2)) {
            java.util.function.Function<com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Request,Boolean> review=req -> {
                try {start.await();allocationService.review(f.root().getId(),f.topup().getId(),req,admin.getId());return true;}
                catch(com.moovpark.moovparkbackend.exceptions.BusinessException ex) {return false;}
                catch(InterruptedException ex) {Thread.currentThread().interrupt();throw new RuntimeException(ex);}
            };
            var a=executor.submit(() -> review.apply(original));var b=executor.submit(() -> review.apply(competing));start.countDown();
            assertThat(java.util.List.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
        }
        var rows=allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(f.wallet().getId());
        assertThat(rows).hasSize(2);assertThat(rows.stream().mapToInt(LegacyPointAllocationReview::getPoints).sum()).isEqualTo(80);
    }
}
