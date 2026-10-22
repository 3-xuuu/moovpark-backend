package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.ManualPaymentProofService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplyDispatcher;
import com.moovpark.moovparkbackend.services.points.PointTopupService;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.repositories.ManualPaymentProofRepository;
import com.moovpark.moovparkbackend.services.points.PointTopupCleanupJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm W2 (docs/WALLET_POINTS_PLAN.md §4.1, §5.2, §7.4): nạp qua app + cổng, chuyển khoản, tại
 * quầy — qua HTTP thật, JWT thật; webhook gọi qua dispatcher như controller cổng thật.
 */
class PointTopupFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired TuitionPaymentApplyDispatcher applyDispatcher;
    @Autowired TuitionPaymentIntentRepository intentRepository;
    @Autowired PointTopupService topupService;
    @Autowired PointTopupRepository topupRepository;
    @Autowired PointWalletRepository walletRepository;
    @Autowired PointLedgerEntryRepository ledgerRepository;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired ManualPaymentProofService proofService;
    @Autowired ManualPaymentProofRepository proofRepository;
    @Autowired PointTopupCleanupJob cleanupJob;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    /**
     * {@code RoleAuditTestSupport} mock {@code PlanQuotaValidator}: {@code assertFeatureAllowed} không ném
     * gì, còn {@code isFeatureAllowed} trả {@code false} — tổ hợp sẽ trông như không có ví điểm.
     */
    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("App + cổng: webhook về 2 lần chỉ cộng 1 lần; hoá đơn là chứng từ thu, không vào doanh thu")
    void gatewayTopUpCreditsOnceAndIsNotRevenue() throws Exception {
        Setup s = setup("PtGw", null);
        User parent = parentOf(s.complex());

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("available").asBoolean()).isTrue();
        assertThat(wallet.get("paidBalance").asInt()).isZero();
        JsonNode packages = json(call(get("/api/app/points/packages"), parent, 200));
        assertThat(packages).hasSize(1);
        assertThat(packages.get(0).get("price").decimalValue()).isEqualByComparingTo("500000");

        JsonNode topup = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201));
        int topupId = topup.get("id").asInt();
        assertThat(topup.get("status").asText()).isEqualTo("PENDING");
        assertThat(topup.get("referenceCode").asText()).isEqualTo("ND" + topupId);

        long intentId = intentFor(s, topupId, "500000").getId();
        assertThat(applyDispatcher.apply(intentId, 500_000, "TX-" + uid(), "PAYOS")).isTrue();
        assertThat(applyDispatcher.apply(intentId, 500_000, "TX-retry", "PAYOS")).isTrue();

        wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("paidBalance").asInt()).isEqualTo(500);
        assertThat(wallet.get("bonusBalance").asInt()).isEqualTo(50);
        assertThat(wallet.get("paidValue").decimalValue()).isEqualByComparingTo("500000");
        Integer walletId = wallet.get("walletId").asInt();
        assertThat(ledgerRepository.findByWalletIdOrderByIdAsc(walletId))
                .extracting(PointLedgerEntry::getEntryType, PointLedgerEntry::getRefId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(PointLedgerEntryType.TOPUP, topupId));

        Invoice receipt = onlyReceipt(topupId);
        assertThat(receipt.getStatus()).isEqualTo(InvoiceStatus.CONFIRMED);
        assertThat(receipt.getInvoiceRequested()).as("§7.17: kế toán xuất VAT theo bảng kê lần nạp").isFalse();
        assertThat(receipt.getPartnerId()).isEqualTo(s.complex().getId());
        assertThat(receipt.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.PAYOS);
        assertThat(invoiceRepository.findConfirmedInRange(List.of(s.complex().getId()), InvoiceStatus.CONFIRMED,
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1)))
                .as("§7.17: nạp là bán — hoá đơn nạp tính doanh thu và royalty")
                .anyMatch(i -> i.getId().equals(receipt.getId()));
        assertThat(jdbcTemplate.queryForObject("SELECT gross_amount FROM revenue_ledger WHERE source_type = 'POINT_TOPUP' "
                + "AND source_ref_id = ?", java.math.BigDecimal.class, topupId)).isEqualByComparingTo("500000");

        JsonNode history = json(call(get("/api/app/points/topups"), parent, 200));
        assertThat(history.get(0).get("status").asText()).isEqualTo("PAID");
        assertThat(history.get(0).get("invoiceId").asInt()).isEqualTo(receipt.getId());
    }

    @Autowired com.moovpark.moovparkbackend.services.points.PointWalletLegalGate legalGate;

    @Test
    @DisplayName("A12-01: mỗi lần nạp chụp phiên bản điều khoản ví; cầu chì pháp lý tắt thì không nhận tiền khách")
    void topUpSnapshotsTermsVersionAndLegalHoldBlocksCustomerFunds() throws Exception {
        Setup s = setup("PtLegal", null);
        User parent = parentOf(s.complex());

        JsonNode topup = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201));
        assertThat(topupRepository.findById(topup.get("id").asInt()).orElseThrow().getTermsVersion())
                .isEqualTo(legalGate.currentTermsVersion()).isNotBlank();

        org.springframework.test.util.ReflectionTestUtils.setField(legalGate, "customerFundsEnabled", false);
        try {
            JsonNode blocked = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 400));
            assertThat(blocked.toString()).contains("POINT_LEGAL_HOLD");
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(legalGate, "customerFundsEnabled", true);
        }
    }

    @Test
    @DisplayName("Webhook sai số tiền: không cộng điểm, lần nạp vẫn PENDING")
    void wrongAmountCreditsNothing() throws Exception {
        Setup s = setup("PtAmt", null);
        User parent = parentOf(s.complex());
        int topupId = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();
        long intentId = intentFor(s, topupId, "500000").getId();

        assertThat(applyDispatcher.apply(intentId, 400_000, "TX-" + uid(), "PAYOS")).isFalse();

        assertThat(topupRepository.findById(topupId).orElseThrow().getStatus()).isEqualTo(PointTopupStatus.PENDING);
        assertThat(json(call(get("/api/app/points/wallet"), parent, 200)).get("paidBalance").asInt()).isZero();
        assertThat(invoiceRepository.findByPointTopupIdIn(List.of(topupId))).isEmpty();
    }

    @Test
    @DisplayName("Giáo viên có ví riêng; tổ hợp không bật ví thì app thấy available=false")
    void teachersHaveTheirOwnWallet() throws Exception {
        Setup s = setup("PtTeach", null);
        User teacher = teacherOf(s.complex());
        JsonNode wallet = json(call(get("/api/app/points/wallet"), teacher, 200));
        assertThat(wallet.get("available").asBoolean()).isTrue();
        assertThat(wallet.get("ownerType").asText()).isEqualTo("TEACHER");
        JsonNode topup = json(call(post("/api/app/points/topups").content(pkgBody(s)), teacher, 201));
        assertThat(topup.get("ownerType").asText()).isEqualTo("TEACHER");

        Partner center = rootCenter("PtNoPts");
        assertThat(json(call(get("/api/app/points/wallet"), parentOf(center), 200)).get("available").asBoolean()).isFalse();
        call(post("/api/app/points/topups").content(pkgBody(s)), parentOf(center), 400);
        call(get("/api/app/points/wallet"), ownerUserOf(s.complex()), 403);
    }

    @Test
    @DisplayName("Nạp tại quầy: lễ tân / kế toán gắn tổ hợp nạp được, bấm 2 lần chỉ nạp 1 lần; người gắn khu, quét cổng bị chặn")
    void counterTopUpRules() throws Exception {
        Setup s = setup("PtPos", null);
        Integer parentId = parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId();
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);
        String key = "pos-" + uid();

        JsonNode first = json(call(post("/api/partner/points/pos/topups")
                .content(counterBody(parentId, s, "CASH", key)), reception, 201));
        JsonNode again = json(call(post("/api/partner/points/pos/topups")
                .content(counterBody(parentId, s, "CASH", key)), reception, 201));
        assertThat(again.get("id").asInt()).isEqualTo(first.get("id").asInt());
        assertThat(first.get("status").asText()).isEqualTo("PAID");
        PointWallet wallet = walletRepository.findById(first.get("walletId").asInt()).orElseThrow();
        assertThat(wallet.getPaidBalance()).isEqualTo(500);
        assertThat(onlyReceipt(first.get("id").asInt()).getPaymentMethod()).isEqualTo(InvoicePaymentMethod.CASH);

        // Cùng khoá nhưng khác người: lỗi của máy quầy, không đoán.
        Integer otherParent = parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId();
        call(post("/api/partner/points/pos/topups").content(counterBody(otherParent, s, "CASH", key)), reception, 400);

        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "BANK_TRANSFER", "acc-off-" + uid())),
                accountant, 403);
        call(put("/api/partner/finance-settings")
                .content("{\"confirmRoles\":[\"RECEPTION\",\"ACCOUNTANT\"]}"), ownerUserOf(s.complex()), 200);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "BANK_TRANSFER", "acc-" + uid())),
                accountant, 201);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "CASH", "own-" + uid())),
                ownerUserOf(s.complex()), 201);

        Partner zone = zoneOf(s.complex(), "Food court", OperatedBy.ROOT);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "CASH", "z-" + uid())),
                staffOf(zone, StaffRole.RECEPTION), 403);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "CASH", "zo-" + uid())),
                ownerUserOf(zone), 403);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "CASH", "g-" + uid())),
                staffOf(s.complex(), StaffRole.GATE_SCANNER), 403);
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "PAYOS", "p-" + uid())),
                reception, 400);

        assertThat(walletRepository.findById(wallet.getId()).orElseThrow().getPaidBalance()).isEqualTo(1500);
    }

    @Test
    @DisplayName("Khoản CREDIT không tính là tiền nạp đã thu và không được huỷ như nạp nhầm")
    void withdrawalCreditIsNotCollectedTopupAndCannotBeVoided() throws Exception {
        Setup s = setup("PtCredit", null);
        User owner = ownerUserOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId();
        // A legacy CREDIT record, imported as fixture; new exits cannot write points.
        var wallet=walletRepository.save(com.moovpark.moovparkbackend.models.PointWallet.builder()
                .rootPartnerId(s.complex().getId()).ownerType(PointWalletOwnerType.PARENT).ownerId(parentId)
                .status(com.moovpark.moovparkbackend.models.enums.PointWalletStatus.ACTIVE).paidBalance(100).build());
        PointTopup credit=topupRepository.save(PointTopup.builder().rootPartnerId(s.complex().getId()).walletId(wallet.getId())
                .channel(com.moovpark.moovparkbackend.models.enums.PointTopupChannel.CREDIT).status(PointTopupStatus.PAID)
                .amount(new BigDecimal("100000")).currencyCode("VND").paidPoints(100).paidAt(LocalDateTime.now()).build());

        Object[] totals = topupRepository.paidTotals(s.complex().getId(),
                LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1)).get(0);
        assertThat(((Number) totals[0]).longValue()).isZero();
        assertThat(((Number) totals[1]).longValue()).isZero();
        assertThat(json(call(post("/api/partner/points/topups/" + credit.getId() + "/void")
                .content("{\"reason\":\"Không được huỷ CREDIT\"}"), owner, 400))
                .get("errorCode").asText()).isEqualTo("POINT_TOPUP_NOT_VOIDABLE");
        assertThat(topupRepository.findById(credit.getId()).orElseThrow().getStatus()).isEqualTo(PointTopupStatus.PAID);
        var csv=call(get("/api/partner/points/topups/export"),owner,200).getResponse().getContentAsString();
        assertThat(csv).contains("receipt_no,topup_id").doesNotContain(",CREDIT,");
    }

    @Test
    @DisplayName("Chuyển khoản + ảnh: chỉ phụ huynh chủ ví; duyệt ảnh thì cộng điểm, hoá đơn BANK_TRANSFER")
    void manualTransferTopUp() throws Exception {
        Setup s = setup("PtMan", null);
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        int topupId = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();

        proofService.listBankAccounts(TuitionPaymentSourceType.POINT_TOPUP, topupId, parentId);
        Integer stranger = parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId();
        assertThatThrownBy(() -> proofService.listBankAccounts(TuitionPaymentSourceType.POINT_TOPUP, topupId, stranger))
                .isInstanceOf(ForbiddenException.class);

        ManualPaymentProof proof = ManualPaymentProof.builder()
                .sourceType(TuitionPaymentSourceType.POINT_TOPUP).sourceRefId(topupId)
                .partnerId(s.complex().getId()).bankOwnerPartnerId(s.complex().getId()).parentId(parentId)
                .proofUrl("https://example.test/proof.png").reviewedBy(ownerUserOf(s.complex()).getId())
                .build();
        assertThat(topupService.applyManualPayment(topupId, proof)).isTrue();
        assertThat(topupService.applyManualPayment(topupId, proof))
                .as("đã PAID: proof thứ hai phải bị từ chối, không được tính là đã nhận tiền").isFalse();

        assertThat(json(call(get("/api/app/points/wallet"), parent, 200)).get("paidBalance").asInt()).isEqualTo(500);
        Invoice receipt = onlyReceipt(topupId);
        assertThat(receipt.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
        assertThat(receipt.getConfirmedBy()).isEqualTo(ownerUserOf(s.complex()).getId());
    }

    @Test
    @DisplayName("Huỷ lần nạp chưa trả: chủ ví huỷ được, có ảnh chờ duyệt thì không; tiền về sau khi huỷ vẫn cộng; job dọn lần nạp treo")
    void cancelPendingTopUps() throws Exception {
        Setup s = setup("PtCancel", null);
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();

        int first = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();
        call(post("/api/app/points/topups/" + first + "/cancel"), parentOf(s.complex()), 404);
        assertThat(json(call(post("/api/app/points/topups/" + first + "/cancel"), parent, 200))
                .get("status").asText()).isEqualTo("CANCELLED");
        assertThat(json(call(post("/api/app/points/topups/" + first + "/cancel"), parent, 400))
                .get("errorCode").asText()).isEqualTo("POINT_TOPUP_NOT_PENDING");

        // Khách lỡ trả trên trang cổng còn mở sau khi huỷ: tiền về là cộng.
        long intentId = intentFor(s, first, "500000").getId();
        assertThat(applyDispatcher.apply(intentId, 500_000, "TX-" + uid(), "PAYOS")).isTrue();
        assertThat(json(call(get("/api/app/points/wallet"), parent, 200)).get("paidBalance").asInt()).isEqualTo(500);
        assertThat(topupRepository.findById(first).orElseThrow().getStatus()).isEqualTo(PointTopupStatus.PAID);

        // Đã gửi ảnh chuyển khoản chờ duyệt: không huỷ được.
        int second = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();
        proofRepository.save(ManualPaymentProof.builder()
                .sourceType(TuitionPaymentSourceType.POINT_TOPUP).sourceRefId(second)
                .partnerId(s.complex().getId()).bankOwnerPartnerId(s.complex().getId()).parentId(parentId)
                .amount(new BigDecimal("500000")).currencyCode("VND")
                .proofUrl("https://example.test/proof.png").build());
        assertThat(json(call(post("/api/app/points/topups/" + second + "/cancel"), parent, 400))
                .get("errorCode").asText()).isEqualTo("POINT_TOPUP_PROOF_PENDING");

        // Job: lần nạp treo quá hạn bị huỷ; lần còn ảnh chờ duyệt thì giữ.
        int stale = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();
        // created_at không cập nhật được qua JPA (updatable = false) — lùi ngày bằng SQL.
        jdbcTemplate.update("UPDATE point_topups SET created_at = ? WHERE id IN (?, ?)",
                LocalDateTime.now().minusDays(10), second, stale);
        cleanupJob.run();
        assertThat(topupRepository.findById(stale).orElseThrow().getStatus()).isEqualTo(PointTopupStatus.CANCELLED);
        assertThat(topupRepository.findById(second).orElseThrow().getStatus()).isEqualTo(PointTopupStatus.PENDING);
    }

    @Test
    @DisplayName("Công tắc kênh nạp: tắt thì app thấy, cổng / quầy trả lỗi rõ ràng")
    void channelSwitches() throws Exception {
        Setup s = setup("PtSwitch", null);
        User owner = ownerUserOf(s.complex());
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "CASH", "k-" + uid())), owner, 201);
        int topupId = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();

        JsonNode program = json(call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\","
                + "\"faceValue\":1000,\"bonusExpiryDays\":90,\"topupGatewayEnabled\":false,\"topupTransferEnabled\":false,"
                + "\"topupCounterEnabled\":false}"), owner, 200));
        assertThat(program.get("topupGatewayEnabled").asBoolean()).isFalse();

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("topupGatewayEnabled").asBoolean()).isFalse();
        assertThat(wallet.get("topupTransferEnabled").asBoolean()).isFalse();

        assertThat(json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 400))
                .get("errorCode").asText()).isEqualTo("POINT_CHANNEL_DISABLED");
        assertThat(json(call(post("/api/app/points/topups/" + topupId + "/payment-intent"), parent, 400))
                .get("errorCode").asText()).isEqualTo("POINT_CHANNEL_DISABLED");
        assertThat(json(call(post("/api/partner/points/pos/topups").content(counterBody(parentId, s, "CASH", "k-" + uid())),
                owner, 400)).get("errorCode").asText()).isEqualTo("POINT_CHANNEL_DISABLED");

        // FE cũ không gửi công tắc: giữ nguyên giá trị đã lưu.
        JsonNode kept = json(call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\","
                + "\"faceValue\":1000,\"bonusExpiryDays\":90}"), owner, 200));
        assertThat(kept.get("topupCounterEnabled").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("Trần điểm nạp chặn lúc tạo lần nạp; tiền đã về thì vẫn cộng dù ví vừa bị khoá")
    void capIsCheckedBeforePaymentNotAfter() throws Exception {
        Setup s = setup("PtCap", 600);
        User parent = parentOf(s.complex());
        int first = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();
        int second = json(call(post("/api/app/points/topups").content(pkgBody(s)), parent, 201)).get("id").asInt();

        long intent1 = intentFor(s, first, "500000").getId();
        assertThat(applyDispatcher.apply(intent1, 500_000, "TX-" + uid(), "PAYOS")).isTrue();
        call(post("/api/app/points/topups").content(pkgBody(s)), parent, 400);

        PointTopup pending = topupRepository.findById(second).orElseThrow();
        PointWallet wallet = walletRepository.findById(pending.getWalletId()).orElseThrow();
        wallet.setStatus(PointWalletStatus.LOCKED);
        walletRepository.save(wallet);
        long intent2 = intentFor(s, second, "500000").getId();
        assertThat(applyDispatcher.apply(intent2, 500_000, "TX-" + uid(), "PAYOS")).isTrue();
        assertThat(walletRepository.findById(wallet.getId()).orElseThrow().getPaidBalance())
                .as("khách đã trả tiền: cộng điểm, không kẹt webhook").isEqualTo(1000);
    }

    // ─────────────────────────── helpers ───────────────────────────

    private record Setup(Partner complex, int packageId) {}

    private Setup setup(String name, Integer maxBalancePoints) throws Exception {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90" + (maxBalancePoints != null ? ",\"maxBalancePoints\":" + maxBalancePoints : "")
                + "}"), owner, 200);
        JsonNode pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201));
        return new Setup(complex, pkg.get("id").asInt());
    }

    private Partner zoneOf(Partner root, String name, OperatedBy operatedBy) {
        Partner zone = branchOf(root, name);
        zone.setOperatedBy(operatedBy);
        return partnerRepository.save(zone);
    }

    /** Intent như {@code createPaymentIntent} sinh ra — không gọi cổng thật trong test. */
    private TuitionPaymentIntent intentFor(Setup s, int topupId, String amount) {
        return intentRepository.save(TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.POINT_TOPUP).sourceRefId(topupId)
                .partnerId(s.complex().getId()).gatewayPartnerId(s.complex().getId())
                .provider(TuitionPaymentProvider.PAYOS)
                .amount(new BigDecimal(amount)).currencyCode("VND")
                .expiresAt(LocalDateTime.now().plusMinutes(30))
                .build());
    }

    private Invoice onlyReceipt(int topupId) {
        List<Invoice> invoices = invoiceRepository.findByPointTopupIdIn(List.of(topupId));
        assertThat(invoices).hasSize(1);
        return invoices.get(0);
    }

    private static String pkgBody(Setup s) {
        return "{\"packageId\":" + s.packageId() + "}";
    }

    private static String counterBody(Integer parentId, Setup s, String method, String key) {
        return "{\"ownerType\":\"PARENT\",\"ownerId\":" + parentId + ",\"packageId\":" + s.packageId()
                + ",\"paymentMethod\":\"" + method + "\",\"requestKey\":\"" + key + "\"}";
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User as, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(request
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON))
                .andReturn();
        String content = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}
