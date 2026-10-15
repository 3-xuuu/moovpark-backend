package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Đợt F: những thứ app khách đọc từ ví — lý do khoá ví, PDF theo ngôn ngữ app, ledger trỏ tới biên nhận. */
class PointAppWalletFlowIT extends PointFlowTestSupport {

    @Test
    @DisplayName("Ví bị khoá: app thấy trạng thái LOCKED kèm lý do; mở khoá thì lý do biến mất")
    void lockReasonIsVisibleToTheCustomerWhileLocked() throws Exception {
        Shop s = shop("AppLock");
        User owner = ownerUserOf(s.complex());
        User parent = parentOf(s.complex());
        topUp(s, parent);
        int walletId = json(call(get("/api/app/points/wallet"), parent, 200)).get("walletId").asInt();
        assertThat(json(call(get("/api/app/points/wallet"), parent, 200)).get("lockReason").isNull()).isTrue();

        call(post("/api/partner/points/wallets/" + walletId + "/lock").content("{\"reason\":\"Báo mất điện thoại\"}"), owner, 200);
        JsonNode locked = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(locked.get("status").asText()).isEqualTo("LOCKED");
        assertThat(locked.get("lockReason").asText()).isEqualTo("Báo mất điện thoại");
        assertThat(locked.get("lockedAt").isNull()).isFalse();

        call(post("/api/partner/points/wallets/" + walletId + "/unlock").content("{\"reason\":\"Đã tìm thấy\"}"), owner, 200);
        JsonNode open = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(open.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(open.get("lockReason").isNull()).isTrue();
    }

    @Test
    @DisplayName("Sổ ví có refId trỏ tới đúng biên nhận; PDF theo ?lang= của app, vẫn là PDF thật")
    void ledgerLinksToReceiptsAndPdfFollowsAppLanguage() throws Exception {
        Shop s = shop("AppPdf");
        User owner = ownerUserOf(s.complex());
        User parent = parentOf(s.complex());
        topUp(s, parent);
        int drink = item(owner, "Nước", 30, "");
        String orderBody = "{\"token\":\"" + token(parent, 100) + "\",\"sellerNodeId\":" + s.complex().getId()
                + ",\"items\":[{\"itemId\":" + drink + ",\"quantity\":1}]}";
        int orderId = json(call(post("/api/partner/points/pos/orders").header("Idempotency-Key", "f-" + uid()).content(orderBody), owner, 201))
                .get("id").asInt();

        JsonNode ledger = json(call(get("/api/app/points/ledger"), parent, 200));
        JsonNode redeem = null;
        JsonNode topupRow = null;
        for (JsonNode e : ledger) {
            if ("REDEEM".equals(e.get("type").asText())) redeem = e;
            if ("TOPUP".equals(e.get("type").asText())) topupRow = e;
        }
        assertThat(redeem).isNotNull();
        assertThat(redeem.get("refId").asInt()).isEqualTo(orderId);
        assertThat(topupRow).isNotNull();

        JsonNode receipt = json(call(get("/api/app/points/orders/" + redeem.get("refId").asInt() + "/receipt"), parent, 200));
        assertThat(receipt.get("receiptNo").asText()).matches("S\\d{2}-\\d{6}");
        for (String lang : new String[] {"vi", "en", "th", "zz"}) {
            byte[] pdf = call(get("/api/app/points/orders/" + orderId + "/receipt.pdf?lang=" + lang), parent, 200)
                    .getResponse().getContentAsByteArray();
            assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        }
        byte[] topupPdf = call(get("/api/app/points/topups/" + topupRow.get("refId").asInt() + "/receipt.pdf?lang=vi"), parent, 200)
                .getResponse().getContentAsByteArray();
        assertThat(new String(topupPdf, 0, 4)).isEqualTo("%PDF");
    }
}
