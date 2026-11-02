package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Gom lý do bounce/lỗi về mã ổn định. Mẫu bounce lấy theo tài liệu webhook của Resend (type, subType, diagnosticCode). */
class CrmDeliveryReasonClassifierTest {

    @Test
    @DisplayName("subType của Resend được tin hơn chữ chẩn đoán")
    void subTypeWins() {
        assertEquals("MAILBOX_NOT_FOUND", CrmDeliveryReasonClassifier.forBounce("Permanent", "NoEmail", "550 spam blocked"));
        assertEquals("MAILBOX_FULL", CrmDeliveryReasonClassifier.forBounce("Transient", "MailboxFull", null));
        assertEquals("MESSAGE_TOO_LARGE", CrmDeliveryReasonClassifier.forBounce("Transient", "MessageTooLarge", null));
        assertEquals("CONTENT_REJECTED", CrmDeliveryReasonClassifier.forBounce("Transient", "ContentRejected", null));
        assertEquals("CONTENT_REJECTED", CrmDeliveryReasonClassifier.forBounce("Transient", "AttachmentRejected", null));
    }

    @Test
    @DisplayName("subType General: mã SMTP trong diagnosticCode quyết định")
    void smtpCodesDecideWhenSubTypeIsGeneral() {
        assertEquals("MAILBOX_NOT_FOUND", CrmDeliveryReasonClassifier.forBounce("Permanent", "General", "smtp; 550 5.1.1 The email account does not exist"));
        assertEquals("DOMAIN_NOT_FOUND", CrmDeliveryReasonClassifier.forBounce("Permanent", "General", "smtp; 550 5.1.2 Domain not found"));
        assertEquals("MAILBOX_FULL", CrmDeliveryReasonClassifier.forBounce("Transient", "General", "452 4.2.2 Mailbox full"));
        assertEquals("BLOCKED_SPAM_POLICY", CrmDeliveryReasonClassifier.forBounce("Permanent", "General", "550 5.7.1 Message rejected due to DMARC policy"));
        assertEquals("BLOCKED_SPAM_POLICY", CrmDeliveryReasonClassifier.forBounce("Permanent", null, "554 blocked as spam by the recipient server"));
    }

    @Test
    @DisplayName("Không có manh mối: Transient là TEMPORARY, còn lại UNKNOWN; Suppressed luôn là SUPPRESSED")
    void fallbacks() {
        assertEquals("TEMPORARY", CrmDeliveryReasonClassifier.forBounce("Transient", "General", null));
        assertEquals("UNKNOWN", CrmDeliveryReasonClassifier.forBounce("Permanent", "General", null));
        assertEquals("UNKNOWN", CrmDeliveryReasonClassifier.forBounce("Undetermined", null, ""));
        assertEquals("SUPPRESSED", CrmDeliveryReasonClassifier.forBounce("Suppressed", "NoEmail", "5.1.1"));
    }

    @Test
    @DisplayName("email.failed: hết hạn mức là QUOTA_REACHED, lý do khác hoặc thiếu là PROVIDER_REJECTED")
    void failedReasons() {
        assertEquals("QUOTA_REACHED", CrmDeliveryReasonClassifier.forFailed("reached_daily_quota"));
        assertEquals("QUOTA_REACHED", CrmDeliveryReasonClassifier.forFailed("reached_monthly_quota"));
        assertEquals("PROVIDER_REJECTED", CrmDeliveryReasonClassifier.forFailed("invalid_from_address"));
        assertEquals("PROVIDER_REJECTED", CrmDeliveryReasonClassifier.forFailed(null));
    }
}
