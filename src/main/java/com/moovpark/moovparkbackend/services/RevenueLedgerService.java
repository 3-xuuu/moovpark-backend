package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueSummary;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.RegistrationRequest;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * RevenueLedgerService — Ghi nhan dong tien vao so cai (append-only).
 * <p>
 * <b>Nguyen tac:</b>
 * <ul>
 *   <li>Moi method la idempotent — goi 2 lan voi cung input khong sinh
 *       duplicate entry (check existsBySourceTypeAndSourceRefId).</li>
 *   <li>Khong expose update/delete — chi insert.</li>
 *   <li>De sua: goi recordReversal de ghi entry doi dau.</li>
 * </ul>
 */
public interface RevenueLedgerService {

    /**
     * Ghi nhan hoc phi tu RegistrationRequest CONFIRMED.
     *
     * @param registration registration vua CONFIRMED
     * @param invoice      invoice da tao (amount lay tu day)
     */
    void recordRegistrationRevenue(RegistrationRequest registration, Invoice invoice);

    /**
     * Ghi nhan doanh thu MoovPass standalone (Entry / Day / Session pass roi).
     * Goi 1 lan cho moi pass duoc generate qua flow standalone.
     *
     * @param pass pass vua tao voi issuePrice > 0
     */
    void recordMoovPassStandaloneRevenue(MoovPassKey pass);

    /**
     * Ghi nhan doanh thu khi nap them buoi (top-up) vao mot MoovPass hien co.
     * <p>
     * KHONG idempotent theo pass id (1 the co the nap nhieu lan, moi lan la 1
     * khoan thu rieng) — day la tac vu admin chu dong, double-click chan o FE.
     * Phan loai vao MOOVPASS_STANDALONE (cung nhom doanh thu MoovPass).
     *
     * @param pass            the vua duoc cong buoi
     * @param amount          so tien thu (> 0)
     * @param note            ghi chu
     * @param custodianNodeId node dang giu tien (L5) — chu STK / quay thu / merchant cua link
     */
    void recordMoovPassTopUp(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId);

    /** Explicit source currency; legacy overload leaves currency unknown. */
    void recordMoovPassTopUp(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId, String currencyCode);

    /** Credit-funded top-up recognizes revenue without collecting new money. */
    void recordMoovPassTopUpCredit(MoovPassKey pass, BigDecimal amount, String note, Integer custodianNodeId, String currencyCode);

    /**
     * Ghi reversal entry am khi registration bi cancel sau CONFIRMED.
     * Khong sua entry goc — chi insert dong moi voi grossAmount/zoneNet/complexNet AM.
     *
     * @param registration registration vua cancel
     * @param reason       ly do — luu vao note
     */
    void recordRegistrationReversal(RegistrationRequest registration, String reason);

    /**
     * Ghi nhan ve ban qua website (L3). Goi ngay sau khi tao invoice CONFIRMED cua
     * guest order, cung transaction. Idempotent theo guest_order_id; bo qua invoice 0d.
     */
    void recordGuestOrderRevenue(Invoice invoice);

    record CreditFunding(Integer sourceRevenueId, Integer custodianNodeId, BigDecimal amount) {}

    /** Move remaining tuition to the destination seller; returned credit funding stays a tuition liability. */
    java.util.List<CreditFunding> recordSessionLotTransfer(java.util.List<SessionLotAccounting.Slice> sources,
            com.moovpark.moovparkbackend.models.EnrollmentTransfer transfer, Integer destinationPartnerId, Integer cashCustodianId);

    /** Carry old tuition and apply credit without attributing the difference to a new cash collector. */
    java.util.List<CreditFunding> recordSessionLotTransferWithCredit(java.util.List<SessionLotAccounting.Slice> sources,
            com.moovpark.moovparkbackend.models.EnrollmentTransfer transfer, Integer destinationPartnerId,
            java.util.List<CreditFunding> creditFunding);

    java.util.List<CreditFunding> recordSessionLotCredit(java.util.List<SessionLotAccounting.Slice> sources,
            BigDecimal amount, Integer exitId, String reason);

    /** C2: refund original purchases even when their sessions moved to another card/class. */
    void recordSessionLotRefund(java.util.List<SessionLotAccounting.Slice> sources, BigDecimal amount,
                                Integer exitId, String reason);

    /**
     * Ghi nhan dang ky su kien co phi (L3). Goi ngay sau khi tao invoice CONFIRMED
     * cua registration, cung transaction. Idempotent theo event_registration_id;
     * bo qua su kien mien phi (invoice 0d).
     */
    void recordEventTicketRevenue(Invoice invoice);

    /**
     * Doi dau EVENT_TICKET khi huy dang ky su kien da duyet (invoice -> REJECTED).
     * Khong co entry goc (su kien mien phi) thi bo qua.
     */
    void recordEventTicketReversal(Integer eventRegistrationId, String reason);

    /**
     * Ví điểm §7.17: bán điểm — doanh thu của root lúc lần nạp PAID. Idempotent theo topup id; bỏ qua số tiền ≤ 0.
     */
    void recordPointTopup(com.moovpark.moovparkbackend.models.PointTopup topup);

    /** Huỷ lần nạp nhầm: đảo dòng POINT_TOPUP gốc. Idempotent. */
    void recordPointTopupVoid(Integer topupId, String reason);

    /**
     * Đóng ví điểm: hoàn {@code amount} tiền điểm nạp chưa tiêu — dòng âm ở root. Idempotent theo
     * {@code refundLedgerId} (dòng REFUND của sổ điểm).
     */
    void recordPointRefund(Integer rootId, Integer refundLedgerId, java.math.BigDecimal amount, String note);

    /** Explicit source currency; legacy overload leaves currency unknown. */
    void recordPointRefund(Integer rootId, Integer refundLedgerId, java.math.BigDecimal amount, String note, String currencyCode);

    /**
     * Một đơn tiêu điểm: dòng của người bán (để đối soát với khu) + dòng bù âm ở root (doanh thu đã ghi lúc nạp).
     * Không ghi khi {@code moneyValue} = 0 (trả toàn bằng điểm thưởng). Idempotent theo order id.
     */
    void recordPointRedemption(com.moovpark.moovparkbackend.models.PointOrder order);

    /** Huỷ đơn tiêu điểm: đảo dòng POINT_REDEMPTION gốc và dòng bù của nó (nếu có). Idempotent. */
    void recordPointRedemptionReversal(Integer pointOrderId, String reason);

    /**
     * Nạp buổi MoovPass trả bằng điểm: dòng {@code MOOVPASS_TOPUP} của người bán + dòng bù âm ở root, giống
     * {@link #recordPointRedemption}.
     */
    void recordMoovPassPaidWithPoints(MoovPassKey pass, BigDecimal amount, String note, Integer rootId);

    /** Explicit source currency; legacy overload leaves currency unknown. */
    void recordMoovPassPaidWithPoints(MoovPassKey pass, BigDecimal amount, String note, Integer rootId, String currencyCode);

    /**
     * Roll-up doanh thu cho 1 partner trong time range.
     * <p>
     * <b>Scope resolution:</b>
     * <ul>
     *   <li>Partner co parentId != null (Zone) -> scope=ZONE, query zone_id.</li>
     *   <li>Partner la Complex/Center root      -> scope=COMPLEX, query complex_id
     *       (gop ca doanh thu Complex root + tat ca Zone con).</li>
     * </ul>
     *
     * @param partnerId partner cua caller (lay tu User authenticated)
     * @param from      ngay bat dau (inclusive)
     * @param to        ngay ket thuc (inclusive, end-of-day)
     * @return summary voi breakdown + daily trend
     */
    PartnerRevenueSummary getSummaryForPartner(Integer partnerId, LocalDate from, LocalDate to);

    /**
     * Same as {@link #getSummaryForPartner(Integer, LocalDate, LocalDate)} but restricted to one ISO currency (no
     * conversion). Rows of other known currencies are left out; unknown-currency rows still require review.
     */
    PartnerRevenueSummary getSummaryForPartner(Integer partnerId, LocalDate from, LocalDate to, String currency);

    /**
     * Additive multi-currency view for a chain with more than one currency.
     * Amounts are never converted across currencies and the NULL currency stays
     * a separate group that requires evidence review.
     */
    com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueCurrencyGroups
    getCurrencyGroupsForPartner(Integer partnerId, LocalDate from, LocalDate to);
}
